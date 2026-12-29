package dev.romagram.mod

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class JsonArraySplicerTest {
    private fun compareWithFullDom(
        kind: String,
        stripAds: Boolean,
        cleanFeed: Boolean,
        rawJson: String
    ): JsonArraySplicer.SpliceResult {
        val bytes = rawJson.toByteArray(Charsets.UTF_8)
        val spliced = JsonArraySplicer.splice(kind, stripAds, cleanFeed, bytes, bytes.size)
        assertNotNull("Expected surgical splice for $kind", spliced)
        assertEquals("Byte length must stay exact", bytes.size, spliced!!.length)

        val domLines = rawJson.split('\n').filter { it.isNotBlank() }.map { line ->
            val obj = JSONObject(line)
            AdFilter.filterResponseDoc(kind, obj, stripAds, cleanFeed)
            obj
        }
        val splicedLines = String(spliced.bytes, 0, spliced.length, Charsets.UTF_8)
            .split('\n')
            .filter { it.isNotBlank() }
            .map { JSONObject(it) }

        assertEquals(domLines.size, splicedLines.size)
        for (i in domLines.indices) {
            assertEquals(domLines[i].toString(), splicedLines[i].toString())
        }
        return spliced
    }

    @Test
    fun timelineSingleLineRemovesFirstMiddleLastAdjacentAndPreservesNested() {
        val json = """{"feed_items":[{"media_or_ad":{"ad_id":"123","caption":{"text":"ad first"}}},{"media_or_ad":{"id":"ok1","caption":{"text":"Привет \"мир\" \\ path"},"extra":{"feed_items":["keep_nested"]}}},{"stories_netego":{"id":"sn1"}},{"suggested_users":{"suggestions":[]}},{"media_or_ad":{"id":"ok2","caption":{"text":"второй пост"}}},{"media_or_ad":{"product_type":"ad","id":"ad_last"}}],"more_available":true}"""
        val res = compareWithFullDom("timeline", stripAds = true, cleanFeed = true, rawJson = json)
        assertTrue(res.changed)
        assertEquals(3, res.removedAds)
        assertEquals(1, res.removedCleanFeed)
    }

    @Test
    fun timelineAllRemovedLeavesEmptyArrayAndExactTrailingNewline() {
        val json = "{\"feed_items\":[{\"media_or_ad\":{\"is_sponsored\":true}},{\"clips_netego\":{\"id\":\"c1\"}}],\"status\":\"ok\"}\n"
        val res = compareWithFullDom("timeline", stripAds = true, cleanFeed = true, rawJson = json)
        assertTrue(res.changed)
        assertEquals(1, res.removedAds)
        assertEquals(1, res.removedCleanFeed)
        val outStr = String(res.bytes, 0, res.length, Charsets.UTF_8)
        assertTrue("Trailing newline must be preserved", outStr.endsWith("\n"))
        assertFalse("Must not create blank line after trailing newline", outStr.endsWith("\n "))
    }

    @Test
    fun timelineNdjsonSplicesMultipleLines() {
        val line1 = """{"feed_items":[{"media_or_ad":{"id":"a"}},{"media_or_ad":{"ad_id":"99"}}],"num_results":2}"""
        val line2 = """{"feed_items":[{"suggested_users":{"x":1}},{"media_or_ad":{"id":"b"}}],"status":"ok"}"""
        val ndjson = "$line1\n$line2\n"
        val res = compareWithFullDom("timeline", stripAds = true, cleanFeed = true, rawJson = ndjson)
        assertTrue(res.changed)
        assertEquals(1, res.removedAds)
        assertEquals(1, res.removedCleanFeed)
    }

    @Test
    fun clipsSplicesBothItemsAndItemsWithAds() {
        val json = """{"items":[{"media":{"id":"c1"}},{"media":{"ad_id":"55"}}],"items_with_ads":[{"media":{"is_ad":true}},{"media":{"id":"c2"}}],"paging_info":{"more_available":false}}"""
        val res = compareWithFullDom("clips", stripAds = true, cleanFeed = false, rawJson = json)
        assertTrue(res.changed)
        assertEquals(2, res.removedAds)
    }

    @Test
    fun cleanOrganicPageReturnsOriginalBufferReference() {
        val json = """{"feed_items":[{"media_or_ad":{"id":"1","caption":{"text":"ordinary post"}}},{"media_or_ad":{"id":"2","caption":{"text":"another post"}}}],"status":"ok"}"""
        val bytes = json.toByteArray(Charsets.UTF_8)
        val res = JsonArraySplicer.splice("timeline", stripAds = true, cleanFeed = true, bytes = bytes, length = bytes.size)
        assertNotNull(res)
        assertFalse(res!!.changed)
        assertSame(bytes, res.bytes)
        assertEquals(0, res.removedAds)
        assertEquals(0, res.removedCleanFeed)
    }

    @Test
    fun responseTransformerUsesSurgicalSpliceWhenPreferred() {
        val json = """{"feed_items":[{"media_or_ad":{"id":"1"}},{"media_or_ad":{"ad_id":"42"}}],"status":"ok"}"""
        val bytes = json.toByteArray(Charsets.UTF_8)
        val out = ResponseTransformer.transform(
            kind = "timeline",
            stripAds = true,
            quality = FeedQuality.AUTO,
            bytes = bytes,
            length = bytes.size,
            collectParsedDocs = true,
            cleanFeed = false,
            preferSurgicalSplice = true
        )
        assertTrue(out.surgicalSpliced)
        assertTrue(out.changed)
        assertEquals(1, out.removedAds)
        assertTrue(out.parsedDocs.isEmpty())
        assertEquals(bytes.size, out.length)
    }
}
