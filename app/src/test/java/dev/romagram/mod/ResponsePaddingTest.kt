package dev.romagram.mod

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ResponsePaddingTest {
    @Test
    fun padsBeforeTrailingNewlineSoNoBlankJsonLineIsCreated() {
        val modified = "{\"a\":1}\n".toByteArray()
        val padded = ResponsePadding.padToOriginalLength(modified, modified.size + 4)!!
        assertEquals(modified.size + 4, padded.size)
        assertEquals("{\"a\":1}    \n", String(padded, Charsets.UTF_8))
        // Only the original trailing newline remains; no extra newline is added.
        assertEquals(1, padded.count { it == '\n'.code.toByte() })
        assertEquals(1, padded.count { it == '}'.code.toByte() })
    }

    @Test
    fun padsBeforeTrailingCrLf() {
        val modified = "{\"a\":1}\r\n".toByteArray()
        val padded = ResponsePadding.padToOriginalLength(modified, modified.size + 3)!!
        assertEquals("{\"a\":1}   \r\n", String(padded, Charsets.UTF_8))
    }

    @Test
    fun padsAtEndWhenThereIsNoTrailingNewline() {
        val modified = "{\"a\":1}".toByteArray()
        val padded = ResponsePadding.padToOriginalLength(modified, modified.size + 5)!!
        assertEquals("{\"a\":1}     ", String(padded, Charsets.UTF_8))
    }

    @Test
    fun preservesMultipleJsonLinesWithNewlinesBetweenThem() {
        val modified = "{\"a\":1}\n{\"b\":2}\n".toByteArray()
        val padded = ResponsePadding.padToOriginalLength(modified, modified.size + 4)!!
        assertEquals("{\"a\":1}\n{\"b\":2}    \n", String(padded, Charsets.UTF_8))
        assertEquals(2, padded.count { it == '\n'.code.toByte() })
    }

    @Test
    fun returnsBodyUnchangedWhenLengthsMatch() {
        val modified = "{\"a\":1}".toByteArray()
        val result = ResponsePadding.padToOriginalLength(modified, modified.size)!!
        assertArrayEquals(modified, result)
    }

    @Test
    fun refusesBodyThatGrewBeyondOriginalLength() {
        assertNull(ResponsePadding.padToOriginalLength("longer".toByteArray(), 3))
    }
}
