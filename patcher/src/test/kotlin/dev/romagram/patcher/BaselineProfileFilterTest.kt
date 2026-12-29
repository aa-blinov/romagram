package dev.romagram.patcher

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.Deflater
import java.util.zip.Inflater

class BaselineProfileFilterTest {
    private data class Spec(
        val name: String,
        val crc: Int,
        val classes: ShortArray,
        val hotRegion: ByteArray,
        val numMethodIds: Int,
        val bitmap: ByteArray
    )

    private data class ParsedDex(
        val name: String,
        val numClasses: Int,
        val crc: Int,
        val numMethodIds: Int,
        val hotMids: List<Int>,
        val hotIcCounts: List<Int>,
        val classTids: List<Int>,
        val bitmap: ByteArray
    ) {
        fun isStartup(mid: Int): Boolean =
            ((bitmap[mid ushr 3].toInt() ushr (mid and 7)) and 1) != 0

        fun isPostStartup(mid: Int): Boolean {
            val pos = mid + numMethodIds
            return ((bitmap[pos ushr 3].toInt() ushr (pos and 7)) and 1) != 0
        }
    }

    private fun buildP010(specs: List<Spec>): ByteArray {
        val headers = ByteArrayOutputStream()
        val bodies = ByteArrayOutputStream()
        for (s in specs) {
            val nameBytes = s.name.toByteArray(Charsets.UTF_8)
            val hb = ByteBuffer.allocate(16 + nameBytes.size).order(ByteOrder.LITTLE_ENDIAN)
            hb.putShort(nameBytes.size.toShort())
            hb.putShort(s.classes.size.toShort())
            hb.putInt(s.hotRegion.size)
            hb.putInt(s.crc)
            hb.putInt(s.numMethodIds)
            hb.put(nameBytes)
            headers.write(hb.array())

            bodies.write(s.hotRegion)
            val cb = ByteBuffer.allocate(s.classes.size * 2).order(ByteOrder.LITTLE_ENDIAN)
            for (c in s.classes) cb.putShort(c)
            bodies.write(cb.array())
            bodies.write(s.bitmap)
        }
        val raw = headers.toByteArray() + bodies.toByteArray()
        val deflater = Deflater(Deflater.BEST_COMPRESSION)
        deflater.setInput(raw)
        deflater.finish()
        val compOut = ByteArrayOutputStream()
        val buf = ByteArray(1024)
        while (!deflater.finished()) {
            val n = deflater.deflate(buf)
            if (n > 0) compOut.write(buf, 0, n)
        }
        deflater.end()
        val comp = compOut.toByteArray()

        val out = ByteBuffer.allocate(17 + comp.size).order(ByteOrder.LITTLE_ENDIAN)
        out.put(byteArrayOf('p'.code.toByte(), 'r'.code.toByte(), 'o'.code.toByte(), 0))
        out.put(byteArrayOf('0'.code.toByte(), '1'.code.toByte(), '0'.code.toByte(), 0))
        out.put(specs.size.toByte())
        out.putInt(raw.size)
        out.putInt(comp.size)
        out.put(comp)
        return out.array()
    }

    private fun parseP010(bytes: ByteArray): List<ParsedDex> {
        val hb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        hb.position(8)
        val numDex = hb.get().toInt() and 0xFF
        val uncompSize = hb.int
        val compSize = hb.int
        val inf = Inflater()
        inf.setInput(bytes, 17, compSize)
        val raw = ByteArray(uncompSize)
        assertEquals(uncompSize, inf.inflate(raw))
        inf.end()

        val bb = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)
        data class H(val name: String, val nCls: Int, val hotSz: Int, val crc: Int, val nMid: Int)
        val headers = (0 until numDex).map {
            val nameLen = bb.short.toInt() and 0xFFFF
            val nCls = bb.short.toInt() and 0xFFFF
            val hotSz = bb.int
            val crc = bb.int
            val nMid = bb.int
            val nameBytes = ByteArray(nameLen)
            bb.get(nameBytes)
            H(String(nameBytes, Charsets.UTF_8), nCls, hotSz, crc, nMid)
        }
        return headers.map { h ->
            val hotEnd = bb.position() + h.hotSz
            val mids = ArrayList<Int>()
            val icCounts = ArrayList<Int>()
            var mid = 0
            while (bb.position() < hotEnd) {
                val delta = bb.short.toInt() and 0xFFFF
                val icCnt = bb.short.toInt() and 0xFFFF
                mid += delta
                mids.add(mid)
                icCounts.add(icCnt)
                repeat(icCnt) {
                    bb.short
                    val mapSz = bb.get().toInt() and 0xFF
                    if (mapSz != 6 && mapSz != 7) {
                        repeat(mapSz) {
                            bb.get()
                            val nc = bb.get().toInt() and 0xFF
                            bb.position(bb.position() + nc * 2)
                        }
                    }
                }
            }
            assertEquals(hotEnd, bb.position())
            val cls = ArrayList<Int>()
            var tid = 0
            repeat(h.nCls) {
                tid += bb.short.toInt() and 0xFFFF
                cls.add(tid)
            }
            val bmBytes = (h.nMid * 2 + 7) / 8
            val bm = ByteArray(bmBytes)
            bb.get(bm)
            ParsedDex(h.name, h.nCls, h.crc, h.nMid, mids, icCounts, cls, bm)
        }
    }

    private fun setBit(bm: ByteArray, pos: Int) {
        bm[pos ushr 3] = (bm[pos ushr 3].toInt() or (1 shl (pos and 7))).toByte()
    }

    @Test
    fun filtersPatchedDexEntriesAndPreservesUntouchedByteForByte() {
        val s1 = Spec("classes.dex", 0x11111111, shortArrayOf(1, 2), byteArrayOf(10, 20, 30), 8, byteArrayOf(0x05, 0x0A))
        val s2 = Spec("classes2.dex", 0x22222222, shortArrayOf(3), byteArrayOf(40, 50), 12, byteArrayOf(0x11, 0x22, 0x33))
        val s3 = Spec("classes6.dex", 0x33333333, shortArrayOf(4, 5, 6), byteArrayOf(60), 4, byteArrayOf(0x0F))

        val original = buildP010(listOf(s1, s2, s3))
        val expected = buildP010(listOf(s2, s3))

        val result = BaselineProfileFilter.filterP010(original, setOf("classes.dex"))
        assertNotNull(result)
        assertEquals(2, result!!.keptDexCount)
        assertEquals(3, result.totalDexCount)
        assertEquals(0, result.remappedDexCount)
        assertArrayEquals(expected, result.bytes)
    }

    @Test
    fun returnsNullOnInvalidMagicOrWhenAllDropped() {
        assertNull(BaselineProfileFilter.filterP010(byteArrayOf(1, 2, 3, 4), emptySet()))
        val s1 = Spec("classes.dex", 0x12345678, shortArrayOf(1), byteArrayOf(1), 4, byteArrayOf(0x01))
        val single = buildP010(listOf(s1))
        assertNull(BaselineProfileFilter.filterP010(single, setOf("classes.dex")))
    }

    @Test
    fun remapsShiftedIdsStripsInlineCachesAndPropagatesCompanionMethods() {
        // Hot methods: oldMid=1 (with 2 inline caches: one normal, one megamorphic=6) and oldMid=3 (ic=0).
        val hotBuf = ByteArrayOutputStream()
        val hb = ByteBuffer.allocate(64).order(ByteOrder.LITTLE_ENDIAN)
        // Method 1, 2 inline caches
        hb.putShort(1) // delta 0 -> 1
        hb.putShort(2) // ic_cnt = 2
        // IC 0: dex_pc=12, dex_map_size=1, dex_profile_idx=0, num_cls=2, tids=[0, 1]
        hb.putShort(12); hb.put(1); hb.put(0); hb.put(2); hb.putShort(0); hb.putShort(1)
        // IC 1: dex_pc=20, dex_map_size=6 (megamorphic, no trailing entries)
        hb.putShort(20); hb.put(6)
        // Method 3, 0 inline caches
        hb.putShort(2) // delta 1 -> 3
        hb.putShort(0) // ic_cnt = 0
        hotBuf.write(hb.array(), 0, hb.position())

        // Old classes (delta-encoded): tid=1, tid=3 (deltas: 1, 2).
        val oldBitmap = ByteArray((4 * 2 + 7) / 8)
        setBit(oldBitmap, 1) // startup for oldMid=1
        setBit(oldBitmap, 1 + 4) // post-startup for oldMid=1
        setBit(oldBitmap, 3 + 4) // post-startup only for oldMid=3

        val patchedOld = Spec(
            name = "classes.dex",
            crc = 0x11111111,
            classes = shortArrayOf(1, 2),
            hotRegion = hotBuf.toByteArray(),
            numMethodIds = 4,
            bitmap = oldBitmap
        )
        val untouched = Spec(
            name = "classes2.dex",
            crc = 0x22222222,
            classes = shortArrayOf(0),
            hotRegion = byteArrayOf(0, 0, 0, 0),
            numMethodIds = 4,
            bitmap = byteArrayOf(0x01)
        )
        val original = buildP010(listOf(patchedOld, untouched))

        val remap = BaselineProfileFilter.DexRemap(
            oldCrc32 = 0x11111111,
            newCrc32 = 0x77778888,
            oldTypeDescriptors = arrayOf("LA;", "LB;", "LC;", "LD;"),
            oldMethodKeys = arrayOf(
                "LA;->m0()V",
                "LB;->hooked()V",
                "LC;->dropped()V",
                "LD;->m3()V"
            ),
            newTypeIndexByDescriptor = mapOf(
                "LA;" to 0,
                "LB;" to 5,
                "LD;" to 2,
                "LNew;" to 1
            ),
            newMethodIndexByKey = mapOf(
                "LA;->m0()V" to 0,
                "LB;->hooked()V" to 2,
                "LB;->hooked\$romagram()V" to 4,
                "LD;->m3()V" to 5
            ),
            newNumMethodIds = 6
        )

        val result = BaselineProfileFilter.remapAndFilterP010(
            original = original,
            remaps = mapOf("classes.dex" to remap),
            untouchedDexCrcs = mapOf("classes2.dex" to 0x22222222)
        )
        assertNotNull(result)
        assertEquals(2, result!!.keptDexCount)
        assertEquals(2, result.totalDexCount)
        assertEquals(1, result.remappedDexCount)

        val parsed = parseP010(result.bytes)
        assertEquals(2, parsed.size)
        val p0 = parsed[0]
        assertEquals("classes.dex", p0.name)
        assertEquals(0x77778888, p0.crc)
        assertEquals(6, p0.numMethodIds)
        // Hot methods sorted: LB;->hooked (2), LB;->hooked$romagram (4), LD;->m3 (5); all ic_cnt == 0.
        assertEquals(listOf(2, 4, 5), p0.hotMids)
        assertEquals(listOf(0, 0, 0), p0.hotIcCounts)
        // Class tids sorted: LD; (2), LB; (5)
        assertEquals(listOf(2, 5), p0.classTids)
        // Bitmap bits preserved & propagated to companion.
        assertFalse(p0.isStartup(0))
        assertTrue(p0.isStartup(2))
        assertTrue(p0.isPostStartup(2))
        assertTrue(p0.isStartup(4))
        assertTrue(p0.isPostStartup(4))
        assertFalse(p0.isStartup(5))
        assertTrue(p0.isPostStartup(5))
        // Untouched entry preserved.
        assertEquals("classes2.dex", parsed[1].name)
        assertEquals(0x22222222, parsed[1].crc)
    }

    @Test
    fun dropsRemappedEntryWhenPrePatchCrcMismatches() {
        val s1 = Spec("classes.dex", 0x11111111, shortArrayOf(0), byteArrayOf(0, 0, 0, 0), 2, byteArrayOf(0x01))
        val s2 = Spec("classes2.dex", 0x22222222, shortArrayOf(0), byteArrayOf(0, 0, 0, 0), 2, byteArrayOf(0x01))
        val original = buildP010(listOf(s1, s2))

        val badRemap = BaselineProfileFilter.DexRemap(
            oldCrc32 = 0x99999999.toInt(),
            newCrc32 = 0x77778888,
            oldTypeDescriptors = arrayOf("LA;"),
            oldMethodKeys = arrayOf("LA;->m0()V", "LA;->m1()V"),
            newTypeIndexByDescriptor = mapOf("LA;" to 0),
            newMethodIndexByKey = mapOf("LA;->m0()V" to 0, "LA;->m1()V" to 1),
            newNumMethodIds = 2
        )

        val result = BaselineProfileFilter.remapAndFilterP010(
            original = original,
            remaps = mapOf("classes.dex" to badRemap),
            untouchedDexCrcs = mapOf("classes2.dex" to 0x22222222)
        )
        assertNotNull(result)
        assertEquals(1, result!!.keptDexCount)
        assertEquals(2, result.totalDexCount)
        assertEquals(0, result.remappedDexCount)
        assertEquals("classes2.dex", parseP010(result.bytes)[0].name)
    }
}
