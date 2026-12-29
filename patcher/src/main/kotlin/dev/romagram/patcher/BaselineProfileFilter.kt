package dev.romagram.patcher

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.TreeSet
import java.util.zip.Deflater
import java.util.zip.Inflater

/**
 * Remaps and filters ART baseline profile P010 files (assets/dexopt/baseline.prof).
 * Untouched DEX entries whose CRC32 matches are preserved byte-for-byte.
 * Patched DEX entries whose pre-patch CRC32 and method count match are remapped
 * onto their new method IDs, type IDs, bitmap layout, and CRC32 (with inline
 * caches stripped so rewritten bytecode offsets cannot confuse dex2oat).
 */
object BaselineProfileFilter {
    private val MAGIC = byteArrayOf('p'.code.toByte(), 'r'.code.toByte(), 'o'.code.toByte(), 0)
    private val VERSION_010 = byteArrayOf('0'.code.toByte(), '1'.code.toByte(), '0'.code.toByte(), 0)
    private const val HEADER_SIZE = 17
    private val MAGIC_PROFM = byteArrayOf('p'.code.toByte(), 'r'.code.toByte(), 'm'.code.toByte(), 0)
    private val VERSION_M002 = byteArrayOf('0'.code.toByte(), '0'.code.toByte(), '2'.code.toByte(), 0)
    private const val PROFM_HEADER_SIZE = 18
    private const val INLINE_CACHE_MEGAMORPHIC = 6
    private const val INLINE_CACHE_MISSING_TYPES = 7

    class DexRemap(
        val oldCrc32: Int,
        val newCrc32: Int,
        val oldTypeDescriptors: Array<String>,
        val oldMethodKeys: Array<String>,
        val newTypeIndexByDescriptor: Map<String, Int>,
        val newMethodIndexByKey: Map<String, Int>,
        val newNumMethodIds: Int,
        val newNumTypeIds: Int = 0,
        val newTypeIdToClassDefIdx: IntArray? = null
    )

    data class UntouchedDexInfo(
        val crc32: Int,
        val numMethodIds: Int,
        val numTypeIds: Int = 0,
        val typeIdToClassDefIdx: IntArray? = null
    )

    class SyntheticDexProfile(
        val dexName: String,
        val dexCrc32: Int,
        val numMethodIds: Int,
        val classTypeIndices: IntArray,
        val hotMethodIndices: IntArray,
        val startupMethodIndices: IntArray,
        val postStartupMethodIndices: IntArray,
        val numTypeIds: Int = 0,
        val typeIdToClassDefIdx: IntArray? = null
    )

    data class FilterResult(
        val bytes: ByteArray,
        val keptDexCount: Int,
        val totalDexCount: Int,
        val remappedDexCount: Int = 0,
        val syntheticDexCount: Int = 0,
        val profmBytes: ByteArray? = null
    )

    private class DexEntry(
        val dexName: String,
        val headerBytes: ByteArray,
        val bodyBytes: ByteArray,
        val classTypeIds: IntArray = IntArray(0),
        val numTypeIds: Int = 0,
        val typeIdToClassDefIdx: IntArray? = null
    )

    private class RawHeader(
        val dexName: String,
        val numClasses: Int,
        val hotMethodRegionSize: Int,
        val dexChecksum: Int,
        val numMethodIds: Int,
        val headerBytes: ByteArray,
        val bodySize: Int
    )

    fun filterP010(
        original: ByteArray,
        dropDexNames: Set<String>,
        expectedDexCrcs: Map<String, Int>? = null
    ): FilterResult? {
        if (dropDexNames.isEmpty()) {
            return remapAndFilterP010(original, emptyMap(), expectedDexCrcs)
        }
        val filteredCrcs = expectedDexCrcs?.filterKeys { it !in dropDexNames }
        return remapAndFilterP010Internal(original, emptyMap(), filteredCrcs, null, dropDexNames, emptyList())
    }

    fun remapAndFilterP010(
        original: ByteArray,
        remaps: Map<String, DexRemap>,
        untouchedDexCrcs: Map<String, Int>? = null
    ): FilterResult? = remapAndFilterP010Internal(original, remaps, untouchedDexCrcs, null, emptySet(), emptyList())

    fun remapAndFilterP010WithInfo(
        original: ByteArray,
        remaps: Map<String, DexRemap>,
        untouchedDexInfo: Map<String, UntouchedDexInfo>?,
        syntheticEntries: List<SyntheticDexProfile> = emptyList()
    ): FilterResult? = remapAndFilterP010Internal(original, remaps, null, untouchedDexInfo, emptySet(), syntheticEntries)

    private fun remapAndFilterP010Internal(
        original: ByteArray,
        remaps: Map<String, DexRemap>,
        untouchedDexCrcs: Map<String, Int>?,
        untouchedDexInfo: Map<String, UntouchedDexInfo>?,
        dropDexNames: Set<String>,
        syntheticEntries: List<SyntheticDexProfile>
    ): FilterResult? {
        if (original.size < HEADER_SIZE) return null
        if (!MAGIC.contentEquals(original.copyOfRange(0, 4))) return null
        if (!VERSION_010.contentEquals(original.copyOfRange(4, 8))) return null

        val headerBuf = ByteBuffer.wrap(original).order(ByteOrder.LITTLE_ENDIAN)
        headerBuf.position(8)
        val numDex = headerBuf.get().toInt() and 0xFF
        val uncompressedSize = headerBuf.int
        val compressedSize = headerBuf.int
        if (numDex <= 0 || uncompressedSize <= 0 || compressedSize <= 0) return null
        if (HEADER_SIZE + compressedSize > original.size) return null

        val inflated = inflate(original, HEADER_SIZE, compressedSize, uncompressedSize) ?: return null
        if (inflated.size != uncompressedSize) return null

        val dataBuf = ByteBuffer.wrap(inflated).order(ByteOrder.LITTLE_ENDIAN)
        dataBuf.position(0)

        val rawHeaders = ArrayList<RawHeader>(numDex)
        for (i in 0 until numDex) {
            val start = dataBuf.position()
            if (start + 16 > inflated.size) return null
            val nameLen = dataBuf.short.toInt() and 0xFFFF
            val numClasses = dataBuf.short.toInt() and 0xFFFF
            val hotMethodRegionSize = dataBuf.int
            val dexChecksum = dataBuf.int // dex checksum (ZIP CRC32)
            val numMethodIds = dataBuf.int
            if (nameLen <= 0 || hotMethodRegionSize < 0 || numMethodIds < 0) return null
            val end = start + 16 + nameLen
            if (end > inflated.size) return null
            val nameBytes = inflated.copyOfRange(start + 16, end)
            val dexName = String(nameBytes, Charsets.UTF_8)
            dataBuf.position(end)
            val methodBitmapBytes = (numMethodIds.toLong() * 2L + 7L) / 8L
            val bodySize = hotMethodRegionSize.toLong() + numClasses.toLong() * 2L + methodBitmapBytes
            if (bodySize < 0L || bodySize > Int.MAX_VALUE) return null
            rawHeaders.add(
                RawHeader(
                    dexName = dexName,
                    numClasses = numClasses,
                    hotMethodRegionSize = hotMethodRegionSize,
                    dexChecksum = dexChecksum,
                    numMethodIds = numMethodIds,
                    headerBytes = inflated.copyOfRange(start, end),
                    bodySize = bodySize.toInt()
                )
            )
        }

        val kept = ArrayList<DexEntry>(numDex + syntheticEntries.size)
        var remappedCount = 0
        var syntheticCount = 0
        var bodyOff = dataBuf.position()
        for (h in rawHeaders) {
            val bodyEnd = bodyOff + h.bodySize
            if (bodyEnd > inflated.size) return null
            val rawBody = inflated.copyOfRange(bodyOff, bodyEnd)
            bodyOff = bodyEnd

            if (h.dexName in dropDexNames) continue

            val remap = remaps[h.dexName]
            if (remap != null) {
                val remapped = remapEntry(h, rawBody, remap) ?: continue
                kept.add(remapped)
                remappedCount++
            } else if (untouchedDexInfo != null) {
                val info = untouchedDexInfo[h.dexName] ?: continue
                if (h.dexChecksum == info.crc32) {
                    val classTids = if (info.typeIdToClassDefIdx != null) {
                        decodeClassTypeIds(rawBody, h.hotMethodRegionSize, h.numClasses) ?: continue
                    } else {
                        IntArray(0)
                    }
                    kept.add(
                        DexEntry(
                            dexName = h.dexName,
                            headerBytes = h.headerBytes,
                            bodyBytes = rawBody,
                            classTypeIds = classTids,
                            numTypeIds = info.numTypeIds,
                            typeIdToClassDefIdx = info.typeIdToClassDefIdx
                        )
                    )
                } else if (h.numMethodIds == info.numMethodIds) {
                    val rechecked = rechecksumAndStripInlineCaches(h, rawBody, info) ?: continue
                    kept.add(rechecked)
                    remappedCount++
                }
            } else {
                if (untouchedDexCrcs != null) {
                    val expected = untouchedDexCrcs[h.dexName] ?: continue
                    if (h.dexChecksum != expected) continue
                }
                kept.add(DexEntry(h.dexName, h.headerBytes, rawBody))
            }
        }
        if (bodyOff != inflated.size) return null
        for (spec in syntheticEntries) {
            val syn = buildSyntheticEntry(spec) ?: continue
            if (kept.size >= 255) break
            kept.add(syn)
            syntheticCount++
        }
        if (kept.isEmpty()) return null

        val outRaw = ByteArrayOutputStream(uncompressedSize + syntheticCount * 1024)
        for (e in kept) outRaw.write(e.headerBytes)
        for (e in kept) outRaw.write(e.bodyBytes)
        val rawBytes = outRaw.toByteArray()
        val deflated = deflate(rawBytes)

        val out = ByteBuffer.allocate(HEADER_SIZE + deflated.size).order(ByteOrder.LITTLE_ENDIAN)
        out.put(MAGIC)
        out.put(VERSION_010)
        out.put(kept.size.toByte())
        out.putInt(rawBytes.size)
        out.putInt(deflated.size)
        out.put(deflated)
        val profm = buildProfmM002(kept)
        return FilterResult(out.array(), kept.size, numDex + syntheticEntries.size, remappedCount, syntheticCount, profm)
    }

    private fun decodeClassTypeIds(body: ByteArray, hotEnd: Int, numClasses: Int): IntArray? {
        if (hotEnd < 0 || hotEnd + numClasses * 2 > body.size) return null
        val bb = ByteBuffer.wrap(body).order(ByteOrder.LITTLE_ENDIAN)
        bb.position(hotEnd)
        val out = IntArray(numClasses)
        var curTid = 0
        for (i in 0 until numClasses) {
            curTid += bb.short.toInt() and 0xFFFF
            out[i] = curTid
        }
        return out
    }

    private fun buildProfmM002(entries: List<DexEntry>): ByteArray? {
        if (entries.isEmpty() || entries.size > 0xFFFF) return null
        if (entries.any { it.numTypeIds <= 0 || it.typeIdToClassDefIdx == null }) return null

        val rawOut = ByteArrayOutputStream(entries.size * 2048)
        val tmp4 = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN)
        val tmp2 = ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN)
        fun writeU16(v: Int) {
            tmp2.clear()
            tmp2.putShort(v.toShort())
            rawOut.write(tmp2.array(), 0, 2)
        }
        fun writeU32(v: Int) {
            tmp4.clear()
            tmp4.putInt(v)
            rawOut.write(tmp4.array(), 0, 4)
        }

        for ((pidx, entry) in entries.withIndex()) {
            val map = entry.typeIdToClassDefIdx ?: return null
            val sortedClassDefs = TreeSet<Int>()
            for (tid in entry.classTypeIds) {
                if (tid in map.indices) {
                    val cdef = map[tid]
                    if (cdef >= 0) sortedClassDefs.add(cdef)
                }
            }
            if (sortedClassDefs.size > 0xFFFF) return null
            val nameBytes = entry.dexName.toByteArray(Charsets.UTF_8)
            writeU16(pidx)
            writeU16(nameBytes.size)
            rawOut.write(nameBytes)
            writeU32(entry.numTypeIds)
            writeU16(sortedClassDefs.size)
            var prev = 0
            for (cdef in sortedClassDefs) {
                val delta = cdef - prev
                if (delta < 0 || delta > 0xFFFF) return null
                writeU16(delta)
                prev = cdef
            }
        }
        val rawBytes = rawOut.toByteArray()
        val deflated = deflate(rawBytes)
        val out = ByteBuffer.allocate(PROFM_HEADER_SIZE + deflated.size).order(ByteOrder.LITTLE_ENDIAN)
        out.put(MAGIC_PROFM)
        out.put(VERSION_M002)
        out.putShort(entries.size.toShort())
        out.putInt(rawBytes.size)
        out.putInt(deflated.size)
        out.put(deflated)
        return out.array()
    }

    private fun rechecksumAndStripInlineCaches(h: RawHeader, body: ByteArray, info: UntouchedDexInfo): DexEntry? {
        val bb = ByteBuffer.wrap(body).order(ByteOrder.LITTLE_ENDIAN)
        val hotEnd = h.hotMethodRegionSize
        if (hotEnd < 0 || hotEnd > body.size) return null

        val hotMids = TreeSet<Int>()
        var curMid = 0
        while (bb.position() < hotEnd) {
            if (bb.position() + 4 > hotEnd) return null
            val delta = bb.short.toInt() and 0xFFFF
            val icCount = bb.short.toInt() and 0xFFFF
            curMid += delta
            if (curMid < 0 || curMid >= h.numMethodIds) return null
            for (ic in 0 until icCount) {
                if (bb.position() + 3 > hotEnd) return null
                bb.short // dex_pc
                val dexMapSize = bb.get().toInt() and 0xFF
                if (dexMapSize != INLINE_CACHE_MEGAMORPHIC && dexMapSize != INLINE_CACHE_MISSING_TYPES) {
                    for (m in 0 until dexMapSize) {
                        if (bb.position() + 2 > hotEnd) return null
                        bb.get() // dex_profile_index
                        val numCls = bb.get().toInt() and 0xFF
                        val skip = numCls * 2
                        if (bb.position() + skip > hotEnd) return null
                        bb.position(bb.position() + skip)
                    }
                }
            }
            hotMids.add(curMid)
        }
        if (bb.position() != hotEnd) return null

        val newHotBuf = ByteBuffer.allocate(hotMids.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        var prevMid = 0
        for (mid in hotMids) {
            val delta = mid - prevMid
            if (delta < 0 || delta > 0xFFFF) return null
            newHotBuf.putShort(delta.toShort())
            newHotBuf.putShort(0)
            prevMid = mid
        }
        val newHotBytes = newHotBuf.array()
        val tailLen = body.size - hotEnd
        val newBody = ByteArray(newHotBytes.size + tailLen)
        System.arraycopy(newHotBytes, 0, newBody, 0, newHotBytes.size)
        if (tailLen > 0) System.arraycopy(body, hotEnd, newBody, newHotBytes.size, tailLen)

        val classTids = if (info.typeIdToClassDefIdx != null) {
            decodeClassTypeIds(body, hotEnd, h.numClasses) ?: return null
        } else {
            IntArray(0)
        }

        val nameBytes = h.dexName.toByteArray(Charsets.UTF_8)
        val newHeader = ByteBuffer.allocate(16 + nameBytes.size).order(ByteOrder.LITTLE_ENDIAN)
        newHeader.putShort(nameBytes.size.toShort())
        newHeader.putShort(h.numClasses.toShort())
        newHeader.putInt(newHotBytes.size)
        newHeader.putInt(info.crc32)
        newHeader.putInt(h.numMethodIds)
        newHeader.put(nameBytes)
        return DexEntry(
            dexName = h.dexName,
            headerBytes = newHeader.array(),
            bodyBytes = newBody,
            classTypeIds = classTids,
            numTypeIds = info.numTypeIds,
            typeIdToClassDefIdx = info.typeIdToClassDefIdx
        )
    }

    private fun buildSyntheticEntry(spec: SyntheticDexProfile): DexEntry? {
        if (spec.numMethodIds < 0) return null
        val sortedClasses = TreeSet<Int>()
        for (tid in spec.classTypeIndices) {
            if (tid >= 0) sortedClasses.add(tid)
        }
        if (sortedClasses.size > 0xFFFF) return null

        val sortedHot = TreeSet<Int>()
        for (mid in spec.hotMethodIndices) {
            if (mid in 0 until spec.numMethodIds) sortedHot.add(mid)
        }

        val hotBuf = ByteBuffer.allocate(sortedHot.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        var prevMid = 0
        for (mid in sortedHot) {
            val delta = mid - prevMid
            if (delta < 0 || delta > 0xFFFF) return null
            hotBuf.putShort(delta.toShort())
            hotBuf.putShort(0)
            prevMid = mid
        }
        val hotBytes = hotBuf.array()

        val classBuf = ByteBuffer.allocate(sortedClasses.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        var prevTid = 0
        for (tid in sortedClasses) {
            val delta = tid - prevTid
            if (delta < 0 || delta > 0xFFFF) return null
            classBuf.putShort(delta.toShort())
            prevTid = tid
        }
        val classBytes = classBuf.array()

        val bitmapBytes = ((spec.numMethodIds.toLong() * 2L + 7L) / 8L).toInt()
        val bitmap = ByteArray(bitmapBytes)
        for (mid in spec.startupMethodIndices) {
            setBitmapBits(bitmap, mid, spec.numMethodIds, startup = true, postStartup = false)
        }
        for (mid in spec.postStartupMethodIndices) {
            setBitmapBits(bitmap, mid, spec.numMethodIds, startup = false, postStartup = true)
        }

        val nameBytes = spec.dexName.toByteArray(Charsets.UTF_8)
        val header = ByteBuffer.allocate(16 + nameBytes.size).order(ByteOrder.LITTLE_ENDIAN)
        header.putShort(nameBytes.size.toShort())
        header.putShort(sortedClasses.size.toShort())
        header.putInt(hotBytes.size)
        header.putInt(spec.dexCrc32)
        header.putInt(spec.numMethodIds)
        header.put(nameBytes)

        val body = ByteArray(hotBytes.size + classBytes.size + bitmap.size)
        System.arraycopy(hotBytes, 0, body, 0, hotBytes.size)
        System.arraycopy(classBytes, 0, body, hotBytes.size, classBytes.size)
        System.arraycopy(bitmap, 0, body, hotBytes.size + classBytes.size, bitmap.size)
        return DexEntry(
            dexName = spec.dexName,
            headerBytes = header.array(),
            bodyBytes = body,
            classTypeIds = sortedClasses.toIntArray(),
            numTypeIds = spec.numTypeIds,
            typeIdToClassDefIdx = spec.typeIdToClassDefIdx
        )
    }

    private fun remapEntry(h: RawHeader, body: ByteArray, remap: DexRemap): DexEntry? {
        if (h.numMethodIds != remap.oldMethodKeys.size) return null

        val bb = ByteBuffer.wrap(body).order(ByteOrder.LITTLE_ENDIAN)
        val hotEnd = h.hotMethodRegionSize
        if (hotEnd < 0 || hotEnd > body.size) return null

        // 1. Remap hot_method_region (strip inline caches to count 0).
        val newHotMids = TreeSet<Int>()
        var curMid = 0
        while (bb.position() < hotEnd) {
            if (bb.position() + 4 > hotEnd) return null
            val delta = bb.short.toInt() and 0xFFFF
            val icCount = bb.short.toInt() and 0xFFFF
            curMid += delta
            if (curMid < 0 || curMid >= remap.oldMethodKeys.size) return null
            for (ic in 0 until icCount) {
                if (bb.position() + 3 > hotEnd) return null
                bb.short // dex_pc
                val dexMapSize = bb.get().toInt() and 0xFF
                if (dexMapSize != INLINE_CACHE_MEGAMORPHIC && dexMapSize != INLINE_CACHE_MISSING_TYPES) {
                    for (m in 0 until dexMapSize) {
                        if (bb.position() + 2 > hotEnd) return null
                        bb.get() // dex_profile_index
                        val numCls = bb.get().toInt() and 0xFF
                        val skip = numCls * 2
                        if (bb.position() + skip > hotEnd) return null
                        bb.position(bb.position() + skip)
                    }
                }
            }
            val oldKey = remap.oldMethodKeys[curMid]
            remap.newMethodIndexByKey[oldKey]?.let { newHotMids.add(it) }
            val companionKey = companionRomagramKey(oldKey)
            remap.newMethodIndexByKey[companionKey]?.let { newHotMids.add(it) }
        }
        if (bb.position() != hotEnd) return null

        // 2. Remap delta-encoded class_indexes.
        val newClassTids = TreeSet<Int>()
        var curTid = 0
        for (i in 0 until h.numClasses) {
            if (bb.position() + 2 > body.size) return null
            val delta = bb.short.toInt() and 0xFFFF
            curTid += delta
            if (curTid < 0 || curTid >= remap.oldTypeDescriptors.size) return null
            val desc = remap.oldTypeDescriptors[curTid]
            remap.newTypeIndexByDescriptor[desc]?.let { newClassTids.add(it) }
        }
        if (newClassTids.size > 0xFFFF) return null

        // 3. Remap method_bitmap (startup bit at mid, post-startup bit at mid + numMethodIds).
        val oldBitmapStart = bb.position()
        val oldBitmapBytes = ((h.numMethodIds.toLong() * 2L + 7L) / 8L).toInt()
        if (oldBitmapStart + oldBitmapBytes != body.size) return null

        val newBitmapBytes = ((remap.newNumMethodIds.toLong() * 2L + 7L) / 8L).toInt()
        val newBitmap = ByteArray(newBitmapBytes)
        val oldNumMethods = h.numMethodIds
        val newNumMethods = remap.newNumMethodIds

        for (oldMid in 0 until oldNumMethods) {
            val startupBit = ((body[oldBitmapStart + (oldMid ushr 3)].toInt() ushr (oldMid and 7)) and 1) != 0
            val postPos = oldMid + oldNumMethods
            val postBit = ((body[oldBitmapStart + (postPos ushr 3)].toInt() ushr (postPos and 7)) and 1) != 0
            if (!startupBit && !postBit) continue

            val oldKey = remap.oldMethodKeys[oldMid]
            remap.newMethodIndexByKey[oldKey]?.let { newMid ->
                setBitmapBits(newBitmap, newMid, newNumMethods, startupBit, postBit)
            }
            val companionKey = companionRomagramKey(oldKey)
            remap.newMethodIndexByKey[companionKey]?.let { newMid ->
                setBitmapBits(newBitmap, newMid, newNumMethods, startupBit, postBit)
            }
        }

        // Encode remapped hot_method_region.
        val newHotBuf = ByteBuffer.allocate(newHotMids.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        var prevMid = 0
        for (mid in newHotMids) {
            val delta = mid - prevMid
            if (delta < 0 || delta > 0xFFFF) return null
            newHotBuf.putShort(delta.toShort())
            newHotBuf.putShort(0) // inline_cache_count = 0
            prevMid = mid
        }
        val newHotBytes = newHotBuf.array()

        // Encode remapped class_indexes.
        val newClassBuf = ByteBuffer.allocate(newClassTids.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        var prevTid = 0
        for (tid in newClassTids) {
            val delta = tid - prevTid
            if (delta < 0 || delta > 0xFFFF) return null
            newClassBuf.putShort(delta.toShort())
            prevTid = tid
        }
        val newClassBytes = newClassBuf.array()

        val nameBytes = h.dexName.toByteArray(Charsets.UTF_8)
        val newHeader = ByteBuffer.allocate(16 + nameBytes.size).order(ByteOrder.LITTLE_ENDIAN)
        newHeader.putShort(nameBytes.size.toShort())
        newHeader.putShort(newClassTids.size.toShort())
        newHeader.putInt(newHotBytes.size)
        newHeader.putInt(remap.newCrc32)
        newHeader.putInt(newNumMethods)
        newHeader.put(nameBytes)

        val newBody = ByteArray(newHotBytes.size + newClassBytes.size + newBitmap.size)
        System.arraycopy(newHotBytes, 0, newBody, 0, newHotBytes.size)
        System.arraycopy(newClassBytes, 0, newBody, newHotBytes.size, newClassBytes.size)
        System.arraycopy(newBitmap, 0, newBody, newHotBytes.size + newClassBytes.size, newBitmap.size)

        return DexEntry(
            dexName = h.dexName,
            headerBytes = newHeader.array(),
            bodyBytes = newBody,
            classTypeIds = newClassTids.toIntArray(),
            numTypeIds = remap.newNumTypeIds,
            typeIdToClassDefIdx = remap.newTypeIdToClassDefIdx
        )
    }

    private fun setBitmapBits(
        bitmap: ByteArray,
        methodIdx: Int,
        numMethodIds: Int,
        startup: Boolean,
        postStartup: Boolean
    ) {
        if (methodIdx < 0 || methodIdx >= numMethodIds) return
        if (startup) {
            val idx = methodIdx ushr 3
            bitmap[idx] = (bitmap[idx].toInt() or (1 shl (methodIdx and 7))).toByte()
        }
        if (postStartup) {
            val bitPos = methodIdx + numMethodIds
            val idx = bitPos ushr 3
            bitmap[idx] = (bitmap[idx].toInt() or (1 shl (bitPos and 7))).toByte()
        }
    }

    private fun companionRomagramKey(methodKey: String): String {
        val paren = methodKey.indexOf('(')
        if (paren <= 0) return "$methodKey\$romagram"
        return methodKey.substring(0, paren) + "\$romagram" + methodKey.substring(paren)
    }

    private fun inflate(input: ByteArray, offset: Int, length: Int, expectedSize: Int): ByteArray? {
        val inflater = Inflater()
        return try {
            inflater.setInput(input, offset, length)
            val out = ByteArray(expectedSize)
            var total = 0
            while (!inflater.finished()) {
                val n = inflater.inflate(out, total, expectedSize - total)
                if (n == 0) {
                    if (inflater.needsInput() || inflater.needsDictionary()) return null
                    if (total >= expectedSize) break
                }
                total += n
            }
            if (total != expectedSize) null else out
        } catch (_: Throwable) {
            null
        } finally {
            inflater.end()
        }
    }

    private fun deflate(input: ByteArray): ByteArray {
        val deflater = Deflater(Deflater.BEST_COMPRESSION)
        return try {
            deflater.setInput(input)
            deflater.finish()
            val out = ByteArrayOutputStream(input.size / 3 + 64)
            val buf = ByteArray(16384)
            while (!deflater.finished()) {
                val n = deflater.deflate(buf)
                if (n > 0) out.write(buf, 0, n)
            }
            out.toByteArray()
        } finally {
            deflater.end()
        }
    }
}
