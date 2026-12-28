package dev.romagram.patcher

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.Deflater
import java.util.zip.Inflater

/**
 * Filters ART baseline profile P010 files (assets/dexopt/baseline.prof) so
 * entries belonging to untouched DEX files stay intact while entries whose
 * bytecode changed (and therefore no longer match method IDs / checksums)
 * are dropped cleanly.
 */
object BaselineProfileFilter {
    private val MAGIC = byteArrayOf('p'.code.toByte(), 'r'.code.toByte(), 'o'.code.toByte(), 0)
    private val VERSION_010 = byteArrayOf('0'.code.toByte(), '1'.code.toByte(), '0'.code.toByte(), 0)
    private const val HEADER_SIZE = 17

    data class FilterResult(
        val bytes: ByteArray,
        val keptDexCount: Int,
        val totalDexCount: Int
    )

    private class DexEntry(
        val dexName: String,
        val headerBytes: ByteArray,
        val bodyBytes: ByteArray
    )

    fun filterP010(
        original: ByteArray,
        dropDexNames: Set<String>,
        expectedDexCrcs: Map<String, Int>? = null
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

        data class RawHeader(
            val dexName: String,
            val dexChecksum: Int,
            val headerBytes: ByteArray,
            val bodySize: Int
        )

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
            rawHeaders.add(RawHeader(dexName, dexChecksum, inflated.copyOfRange(start, end), bodySize.toInt()))
        }

        val entries = ArrayList<DexEntry>(numDex)
        var bodyOff = dataBuf.position()
        for (h in rawHeaders) {
            val bodyEnd = bodyOff + h.bodySize
            if (bodyEnd > inflated.size) return null
            entries.add(DexEntry(h.dexName, h.headerBytes, inflated.copyOfRange(bodyOff, bodyEnd)))
            bodyOff = bodyEnd
        }
        if (bodyOff != inflated.size) return null

        val crcByName = rawHeaders.associate { it.dexName to it.dexChecksum }
        val kept = entries.filter { entry ->
            if (entry.dexName in dropDexNames) return@filter false
            if (expectedDexCrcs != null) {
                val expected = expectedDexCrcs[entry.dexName] ?: return@filter false
                if (crcByName[entry.dexName] != expected) return@filter false
            }
            true
        }
        if (kept.isEmpty()) return null

        val outRaw = ByteArrayOutputStream(uncompressedSize)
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
        return FilterResult(out.array(), kept.size, numDex)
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
        val deflater = Deflater(Deflater.DEFAULT_COMPRESSION)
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
