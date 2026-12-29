package dev.romagram.mod

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.util.zip.Adler32

class ResponsePipelineTest {
    @Test
    fun exposedStreamWritesHeapSliceAndDirectBuffersWithoutMutatingPosition() {
        val out = ExposedByteArrayOutputStream(8)
        val adler = Adler32()
        val expectedAdler = Adler32()

        val backing = "xxHELLO_WORLDyy".toByteArray(Charsets.UTF_8)
        val heapSlice = ByteBuffer.wrap(backing, 2, 11)
        val written1 = out.writeFrom(heapSlice, adler)
        assertEquals(11, written1)
        assertEquals(2, heapSlice.position())
        assertEquals(13, heapSlice.limit())
        expectedAdler.update(backing, 2, 11)

        val tail = "!!DIRECT_DATA!!".toByteArray(Charsets.UTF_8)
        val direct = ByteBuffer.allocateDirect(tail.size)
        direct.put(tail).flip()
        val written2 = out.writeFrom(direct, adler)
        assertEquals(tail.size, written2)
        assertEquals(0, direct.position())
        assertEquals(tail.size, direct.limit())
        expectedAdler.update(tail)

        val combined = String(out.internalBuffer(), 0, out.size(), Charsets.UTF_8)
        assertEquals("HELLO_WORLD!!DIRECT_DATA!!", combined)
        assertEquals(expectedAdler.value, adler.value)
    }

    @Test
    fun adFilterCoversAllSevenEndpointKinds() {
        val timeline = JSONObject("""{"feed_items":[{"media_or_ad":{"pk":"1"}},{"media_or_ad":{"pk":"2","ad_id":"999"}},{"stories_netego":{}}]}""")
        assertEquals(2, AdFilter.filterResponseDoc("timeline", timeline))
        assertEquals(1, timeline.getJSONArray("feed_items").length())

        val tray = JSONObject("""{"tray":[{"user":{"pk":"1"},"reel_type":"user_reel"},{"user":{"pk":"2"},"reel_type":"netego_reel"},{"reel_type":"user_reel"}]}""")
        assertEquals(2, AdFilter.filterResponseDoc("tray", tray))
        assertEquals(1, tray.getJSONArray("tray").length())

        val stream = JSONObject("""{"reels":{"a":{"user":{"pk":"1"},"reel_type":"user_reel"},"b":{"user":{"pk":"2"},"reel_type":"ad_reel"},"c":{"reel_type":"user_reel"}}}""")
        assertEquals(2, AdFilter.filterResponseDoc("reels_media_stream", stream))
        assertEquals(1, stream.getJSONObject("reels").length())

        val injected = JSONObject("""{"reels":{"x":{},"y":{}}}""")
        assertEquals(2, AdFilter.filterResponseDoc("injected_reels", injected))
        assertEquals(0, injected.getJSONObject("reels").length())

        val clips = JSONObject("""{"items":[{"media":{"pk":"1"}},{"media":{"pk":"2","product_type":"ad"}}],"items_with_ads":[{"media":{"pk":"3","is_sponsored":true}}]}""")
        assertEquals(2, AdFilter.filterResponseDoc("clips", clips))
        assertEquals(1, clips.getJSONArray("items").length())
        assertEquals(0, clips.getJSONArray("items_with_ads").length())

        val explore = JSONObject("""{"sectional_items":[{"layout_content":{"medias":[{"media":{"pk":"1","ad_id":123}}]}},{"layout_content":{"medias":[{"media":{"pk":"2"}},{"media":{"pk":"3","injected":{"ad_id":"1"}}}]}}]}""")
        assertEquals(2, AdFilter.filterResponseDoc("explore", explore))
        assertEquals(1, explore.getJSONArray("sectional_items").length())
        assertEquals(1, explore.getJSONArray("sectional_items").getJSONObject(0).getJSONObject("layout_content").getJSONArray("medias").length())

        val asyncAds = JSONObject("""{"ad_media_items":[{"pk":"1"}],"netego_media_items":[{"pk":"2"}],"more_available_ad_media":true}""")
        assertEquals(2, AdFilter.filterResponseDoc("async_ads", asyncAds))
        assertFalse(asyncAds.getBoolean("more_available_ad_media"))
    }

    @Test
    fun transformerPreservesLengthOnSingleAndMultiLineAndCapturesParsedDocs() {
        val raw = """{"feed_items":[{"media_or_ad":{"pk":"1","media_type":1,"image_versions2":{"candidates":[{"width":320,"height":320,"url":"https://cdn/320.jpg"},{"width":1080,"height":1080,"url":"https://cdn/1080.jpg"}]}}},{"media_or_ad":{"pk":"2","ad_id":"777"}}]}""" + "\n"
        val bytes = raw.toByteArray(Charsets.UTF_8)
        val out = ResponseTransformer.transform("timeline", true, FeedQuality.SAVER, bytes, bytes.size, collectParsedDocs = true)
        assertTrue(out.changed)
        assertEquals(bytes.size, out.length)
        assertEquals(1, out.removedAds)
        assertEquals(1, out.qualityChanges)
        assertEquals(1, out.parsedDocs.size)
        val reparsed = JSONObject(String(out.bytes, 0, out.length, Charsets.UTF_8))
        assertEquals(1, reparsed.getJSONArray("feed_items").length())

        // Clean body with AUTO quality returns original array untouched.
        val clean = """{"feed_items":[{"media_or_ad":{"pk":"1"}}]}"""
        val cleanBytes = clean.toByteArray(Charsets.UTF_8)
        val cleanOut = ResponseTransformer.transform("timeline", true, FeedQuality.AUTO, cleanBytes, cleanBytes.size, collectParsedDocs = true)
        assertFalse(cleanOut.changed)
        assertSame(cleanBytes, cleanOut.bytes)
        assertEquals(1, cleanOut.parsedDocs.size)

        // Multi-line NDJSON body preserves trailing newline structure and byte length.
        val ndjson = """{"feed_items":[{"media_or_ad":{"pk":"1"}}]}""" + "\n" +
            """{"feed_items":[{"media_or_ad":{"pk":"2","is_ad":true}}]}""" + "\n"
        val ndBytes = ndjson.toByteArray(Charsets.UTF_8)
        val ndOut = ResponseTransformer.transform("timeline", true, FeedQuality.AUTO, ndBytes, ndBytes.size, collectParsedDocs = true)
        assertTrue(ndOut.changed)
        assertEquals(ndBytes.size, ndOut.length)
        assertEquals(2, ndOut.parsedDocs.size)
        assertEquals(2, ndOut.bytes.count { it == '\n'.code.toByte() })
    }

    @Test
    fun dedupCacheMatchesConsumesOnceAndRespectsBoundsAndTtl() {
        val cache = TransformDedupCache(maxEntries = 2, maxTotalBytes = 100L, ttlMs = 1000L)
        val req1 = Any()
        val req2 = Any()
        val req3 = Any()
        val payload = "modified".toByteArray(Charsets.UTF_8)

        cache.put(req1, 20, 111L, true, FeedQuality.AUTO, false, payload, payload.size, nowMs = 100L)
        assertEquals(1, cache.size())
        assertEquals(payload.size.toLong(), cache.retainedBytes())

        // Mismatched checksum or settings miss without evicting.
        assertNull(cache.takeIfMatching(req1, 20, 999L, true, FeedQuality.AUTO, nowMs = 200L))
        assertNull(cache.takeIfMatching(req1, 20, 111L, false, FeedQuality.AUTO, nowMs = 200L))
        assertEquals(1, cache.size())

        // Exact match returns entry and consumes it immediately.
        val hit = cache.takeIfMatching(req1, 20, 111L, true, FeedQuality.AUTO, nowMs = 200L)
        assertNotNull(hit)
        assertFalse(hit!!.unchanged)
        assertEquals(payload.size, hit.outputLength)
        assertEquals(0, cache.size())
        assertEquals(0L, cache.retainedBytes())

        // Unchanged entry retains zero bytes.
        cache.put(req1, 50, 222L, true, FeedQuality.AUTO, true, payload, 50, nowMs = 300L)
        assertEquals(0L, cache.retainedBytes())
        val unchangedHit = cache.takeIfMatching(req1, 50, 222L, true, FeedQuality.AUTO, nowMs = 350L)
        assertNotNull(unchangedHit)
        assertTrue(unchangedHit!!.unchanged)
        assertNull(unchangedHit.outputBytes)

        // TTL expiry.
        cache.put(req1, 10, 1L, true, FeedQuality.AUTO, false, payload, payload.size, nowMs = 1000L)
        assertNull(cache.takeIfMatching(req1, 10, 1L, true, FeedQuality.AUTO, nowMs = 2500L))

        // Max entries eviction.
        cache.put(req1, 10, 1L, true, FeedQuality.AUTO, false, payload, payload.size, nowMs = 3000L)
        cache.put(req2, 10, 2L, true, FeedQuality.AUTO, false, payload, payload.size, nowMs = 3000L)
        cache.put(req3, 10, 3L, true, FeedQuality.AUTO, false, payload, payload.size, nowMs = 3000L)
        assertEquals(2, cache.size())
        assertNull(cache.takeIfMatching(req1, 10, 1L, true, FeedQuality.AUTO, nowMs = 3001L))

        // cleanFeed flag differentiates cache entries.
        cache.clear()
        cache.put(req1, 40, 333L, true, FeedQuality.AUTO, false, payload, payload.size, nowMs = 4000L, cleanFeed = true)
        assertNull(cache.takeIfMatching(req1, 40, 333L, true, FeedQuality.AUTO, nowMs = 4100L, cleanFeed = false))
        assertEquals(1, cache.size())
        assertNotNull(cache.takeIfMatching(req1, 40, 333L, true, FeedQuality.AUTO, nowMs = 4100L, cleanFeed = true))
        cache.clear()
        assertEquals(0, cache.size())
    }

    @Test
    fun cleanFeedRemovesJunkButPreservesOrganicPostsAndDemarcators() {
        val raw = """{"feed_items":[""" +
            """{"media_or_ad":{"pk":"organic_1"}},""" +
            """{"media_or_ad":{"pk":"organic_2","inventory_source":"media_or_ad"}},""" +
            """{"media_or_ad":{"pk":"organic_3","inventory_source":"following"}},""" +
            """{"media_or_ad":{"pk":"organic_4","inventory_source":"connected"}},""" +
            """{"media_or_ad":{"pk":"organic_5","inventory_source":"favorites"}},""" +
            """{"end_of_feed_demarcator":{"id":"eof_1"}},""" +
            """{"follow_requests":{"count":2}},""" +
            """{"explore_story":{"id":"exp_1"}},""" +
            """{"suggested_users":{"id":"su_1"}},""" +
            """{"threads_in_feed_unit":{"id":"th_1"}},""" +
            """{"text_post_app_thread":{"id":"tp_1"}},""" +
            """{"clips_netego":{"id":"cn_1"}},""" +
            """{"bloks_netego":{"id":"bn_1"}},""" +
            """{"separator_header":{"id":"sh_1"}},""" +
            """{"media_or_ad":{"pk":"rec_1","inventory_source":"recommended_explore_grid_cover_model"}},""" +
            """{"media_or_ad":{"pk":"rec_2","is_eof":true}},""" +
            """{"media_or_ad":{"pk":"rec_3","feed_recs_hide_reasons":[]}},""" +
            """{"media_or_ad":{"pk":"ad_1","ad_id":"999"}}""" +
            """]}"""

        // cleanFeed = true, stripAds = false: removes 10 junk items, keeps 7 organic/demarcator + 1 ad.
        val docCleanOnly = JSONObject(raw)
        assertEquals(10, AdFilter.filterResponseDoc("timeline", docCleanOnly, stripAds = false, cleanFeed = true))
        assertEquals(8, docCleanOnly.getJSONArray("feed_items").length())

        // Both enabled: removes 1 ad + 10 junk items, keeps 7 organic/demarcator items.
        val bytes = raw.toByteArray(Charsets.UTF_8)
        val outBoth = ResponseTransformer.transform(
            kind = "timeline",
            stripAds = true,
            quality = FeedQuality.AUTO,
            bytes = bytes,
            length = bytes.size,
            collectParsedDocs = true,
            cleanFeed = true
        )
        assertTrue(outBoth.changed)
        assertEquals(bytes.size, outBoth.length)
        assertEquals(1, outBoth.removedAds)
        assertEquals(10, outBoth.removedCleanFeed)
        val keptItems = JSONObject(String(outBoth.bytes, 0, outBoth.length, Charsets.UTF_8)).getJSONArray("feed_items")
        assertEquals(7, keptItems.length())

        // cleanFeed = false leaves suggested/Threads items untouched.
        val outAdsOnly = ResponseTransformer.transform(
            kind = "timeline",
            stripAds = true,
            quality = FeedQuality.AUTO,
            bytes = bytes,
            length = bytes.size,
            collectParsedDocs = false,
            cleanFeed = false
        )
        assertTrue(outAdsOnly.changed)
        assertEquals(1, outAdsOnly.removedAds)
        assertEquals(0, outAdsOnly.removedCleanFeed)
        assertEquals(17, JSONObject(String(outAdsOnly.bytes, 0, outAdsOnly.length, Charsets.UTF_8)).getJSONArray("feed_items").length())

        // NDJSON body with Clean Feed preserves byte length and newline count.
        val ndjson = """{"feed_items":[{"media_or_ad":{"pk":"1"}},{"suggested_users":{"id":"s1"}}]}""" + "\n" +
            """{"feed_items":[{"threads_in_feed_unit":{"id":"t1"}},{"media_or_ad":{"pk":"2"}}]}""" + "\n"
        val ndBytes = ndjson.toByteArray(Charsets.UTF_8)
        val ndOut = ResponseTransformer.transform(
            kind = "timeline",
            stripAds = false,
            quality = FeedQuality.AUTO,
            bytes = ndBytes,
            length = ndBytes.size,
            collectParsedDocs = false,
            cleanFeed = true
        )
        assertTrue(ndOut.changed)
        assertEquals(ndBytes.size, ndOut.length)
        assertEquals(0, ndOut.removedAds)
        assertEquals(2, ndOut.removedCleanFeed)
        assertEquals(2, ndOut.bytes.count { it == '\n'.code.toByte() })
    }

    @Test
    fun benchmarkPipelineOnRealisticTimeline() {
        val items = JSONArray()
        for (i in 0 until 80) {
            val media = JSONObject()
                .put("pk", "1000$i")
                .put("media_type", 1)
                .put("user", JSONObject().put("pk", "500$i").put("username", "creator_$i").put("full_name", "Creator $i"))
                .put("caption", JSONObject().put("text", "Hello world caption number $i with extra details"))
                .put("image_versions2", JSONObject().put("candidates", JSONArray()
                    .put(JSONObject().put("width", 320).put("height", 320).put("url", "https://cdn.example.com/$i/320.jpg?sig=abc"))
                    .put(JSONObject().put("width", 720).put("height", 720).put("url", "https://cdn.example.com/$i/720.jpg?sig=abc"))
                    .put(JSONObject().put("width", 1080).put("height", 1080).put("url", "https://cdn.example.com/$i/1080.jpg?sig=abc"))
                ))
            if (i % 8 == 0) media.put("ad_id", "ad_$i")
            items.put(JSONObject().put("media_or_ad", media))
        }
        val bodyBytes = JSONObject().put("feed_items", items).toString().toByteArray(Charsets.UTF_8)
        assertTrue("expected multi-KB payload", bodyBytes.size > 30_000)

        val mediaCache = MediaCache(300)
        val userDir = UserDirectory(4000)
        val startNs = System.nanoTime()
        for (iter in 0 until 5) {
            val out = ResponseTransformer.transform("timeline", true, FeedQuality.BALANCED, bodyBytes, bodyBytes.size, collectParsedDocs = true)
            assertTrue(out.changed)
            assertEquals(bodyBytes.size, out.length)
            assertEquals(10, out.removedAds)
            MediaIndexer.indexParsedDocs("https://i.instagram.com/api/v1/feed/timeline/", out.parsedDocs, mediaCache, userDir)
        }
        for (i in 0 until 1000) {
            assertFalse(TelemetryUrlFilter.isTelemetryUri("i.instagram.com", "/api/v1/feed/timeline/"))
            assertEquals("timeline", EndpointClassifier.classifyPath("/api/v1/feed/timeline/").adKind)
        }
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
        assertEquals(70, mediaCache.size())
        assertTrue("pipeline benchmark took ${elapsedMs}ms (>5000ms)", elapsedMs < 5000L)
    }
}
