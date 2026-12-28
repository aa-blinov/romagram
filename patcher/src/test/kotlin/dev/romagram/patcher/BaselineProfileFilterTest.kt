package dev.romagram.patcher

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.Deflater

class BaselineProfileFilterTest {
    private data class Spec(
        val name: String,
        val crc: Int,
        val classes: ShortArray,
        val hotRegion: ByteArray,
        val numMethodIds: Int,
        val bitmap: ByteArray
    )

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
        val deflater = Deflater()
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
        assertArrayEquals(expected, result.bytes)
    }

    @Test
    fun returnsNullOnInvalidMagicOrWhenAllDropped() {
        assertNull(BaselineProfileFilter.filterP010(byteArrayOf(1, 2, 3, 4), emptySet()))
        val s1 = Spec("classes.dex", 0x12345678, shortArrayOf(1), byteArrayOf(1), 4, byteArrayOf(0x01))
        val single = buildP010(listOf(s1))
        assertNull(BaselineProfileFilter.filterP010(single, setOf("classes.dex")))
    }
}
