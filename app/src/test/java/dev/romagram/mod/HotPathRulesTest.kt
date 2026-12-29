package dev.romagram.mod

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HotPathRulesTest {
    @Test
    fun telemetryMatcherAcceptsKnownTelemetryUrls() {
        val telemetry = listOf(
            "https://graph.instagram.com/logging_client_events",
            "https://graph.instagram.com/pigeon_nest?x=1",
            "https://i.instagram.com/api/v1/logging_client_events",
            "https://i.instagram.com/api/v1/pigeon_nest",
            "https://www.facebook.com/mobile/extra_data_collector",
            "https://www.facebook.com/sonar_prober",
            "https://graph.instagram.com/rmd/?fields=id",
            "https://www.google-analytics.com/collect",
            "https://app-measurement.com/a",
            "https://sub.app-measurement.com/a",
            "https://firebaselogging.googleapis.com/v1/log",
            "https://o123.ingest.sentry.io/api/1/envelope/",
            "https://fbpigeon.instagram.com/anything",
            "https://GRAPH.INSTAGRAM.COM/LOGGING_CLIENT_EVENTS"
        )
        for (url in telemetry) {
            assertTrue("expected telemetry: $url", TelemetryUrlMatcher.isTelemetryUrl(url))
        }
    }

    @Test
    fun telemetryMatcherIgnoresNormalApiAndMediaUrls() {
        val normal = listOf(
            "",
            "https://i.instagram.com/api/v1/feed/timeline/",
            "https://i.instagram.com/api/v1/clips/discover/",
            "https://scontent.cdninstagram.com/v/t51/video.mp4",
            "https://graph.instagram.com/me?fields=id,username",
            "https://www.instagram.com/p/abc123/",
            "https://example.com/rmd"
        )
        for (url in normal) {
            assertFalse("expected normal: $url", TelemetryUrlMatcher.isTelemetryUrl(url))
        }
    }

    @Test
    fun responseRewriteRulesSkipTimelineWithoutAdMarkers() {
        val plain = """{"feed_items":[{"media_or_ad":{"pk":"1","image_versions2":{"candidates":[]}}}]}"""
        assertFalse(ResponseRewriteRules.adsMayChange("timeline", plain))
        assertFalse(ResponseRewriteRules.adsMayChange("timeline", """{"feed_items":[{"product_type":"feed"}]}"""))
        assertFalse(ResponseRewriteRules.adsMayChange("clips", """{"items":[{"product_type":"clips"}]}"""))
        assertFalse(ResponseRewriteRules.adsMayChange("timeline", """{"feed_items":[{"product_type":"carousel_container"}]}""".toByteArray()))
        assertTrue(ResponseRewriteRules.adsMayChange("timeline", """{"feed_items":[{"ad_id":"123"}]}"""))
        assertTrue(ResponseRewriteRules.adsMayChange("timeline", """{"feed_items":[{"stories_netego":{}}]}"""))
        assertTrue(ResponseRewriteRules.adsMayChange("timeline", """{"feed_items":[{"product_type":"ad"}]}"""))
        assertTrue(ResponseRewriteRules.adsMayChange("timeline", """{"feed_items":[{"product_type":"ad_preview"}]}"""))
        assertTrue(ResponseRewriteRules.adsMayChange("timeline", """{"feed_items":[{"product_type":"ad_preview"}]}""".toByteArray()))
        assertTrue(ResponseRewriteRules.adsMayChange("timeline", """{"feed_items":[{"ad":{"campaign":"x"}}]}"""))
        assertTrue(ResponseRewriteRules.adsMayChange("clips", """{"items":[{"is_sponsored":true}]}"""))
        assertTrue(ResponseRewriteRules.adsMayChange("explore", """{"sectional_items":[{"injected":{}}]}"""))
    }

    @Test
    fun responseRewriteRulesKeepFullParseForTrayAndReelsStreams() {
        val plain = """{"tray":[{"media_or_ad":{"pk":"1"}}]}"""
        assertTrue(ResponseRewriteRules.adsMayChange("tray", plain))
        assertTrue(ResponseRewriteRules.adsMayChange("reels_media_stream", plain))
        assertFalse(ResponseRewriteRules.adsMayChange("injected_reels", plain))
        assertTrue(ResponseRewriteRules.adsMayChange("injected_reels", """{"reels":{"a":{}}}"""))
        assertFalse(ResponseRewriteRules.adsMayChange("async_ads", plain))
        assertTrue(ResponseRewriteRules.adsMayChange("async_ads", """{"ad_media_items":[]}"""))
        assertTrue(ResponseRewriteRules.adsMayChange("async_ads", """{"netego_media_items":[]}"""))
    }

    @Test
    fun qualityRuleOnlyRunsWhenCandidateKeysExist() {
        assertFalse(ResponseRewriteRules.qualityMayChange("""{"feed_items":[]}"""))
        assertTrue(ResponseRewriteRules.qualityMayChange("""{"image_versions2":{"candidates":[]}}"""))
        assertTrue(ResponseRewriteRules.qualityMayChange("""{"video_versions":[]}"""))
        assertTrue(ResponseRewriteRules.qualityMayChange("""{"image_versions":{}}"""))
    }

    @Test
    fun bytePrefilterMatchesStringRules() {
        assertFalse(ResponseRewriteRules.adsMayChange("timeline", """{"feed_items":[]}""".toByteArray()))
        assertTrue(ResponseRewriteRules.adsMayChange("timeline", """{"feed_items":[{"ad_id":"1"}]}""".toByteArray()))
        assertTrue(ResponseRewriteRules.adsMayChange("clips", """{"items":[{"ad":{"x":1}}]}""".toByteArray()))
        assertTrue(ResponseRewriteRules.adsMayChange("tray", """{"tray":[]}""".toByteArray()))
        assertFalse(ResponseRewriteRules.adsMayChange("injected_reels", """{"items":[]}""".toByteArray()))
        assertTrue(ResponseRewriteRules.adsMayChange("injected_reels", """{"reels":{}}""".toByteArray()))
        assertTrue(ResponseRewriteRules.adsMayChange("async_ads", """{"ad_media_items":[]}""".toByteArray()))
        assertTrue(ResponseRewriteRules.adsMayChange("async_ads", """{"netego_media_items":[]}""".toByteArray()))
        assertFalse(ResponseRewriteRules.qualityMayChange("""{"feed_items":[]}""".toByteArray()))
        assertTrue(ResponseRewriteRules.qualityMayChange("""{"video_versions":[]}""".toByteArray()))
        assertTrue(ResponseRewriteRules.qualityMayChange("""{"image_versions2":{}}""".toByteArray()))
    }

    @Test
    fun singlePassScannerMatchesEveryMarkerAndHandlesBoundaries() {
        val adMarkers = listOf(
            "\"ad_preview\"", "\"ad_id\"", "\"ad\"", "\"injected\"",
            "\"is_sponsored\"", "\"is_ad\"", "\"sponsored\"", "\"ad_tag\"", "\"stories_netego\""
        )
        for (marker in adMarkers) {
            for (sample in listOf(marker, "prefix:$marker", "$marker:suffix", "   $marker   ")) {
                val b = sample.toByteArray(Charsets.US_ASCII)
                assertTrue("missing ad marker $marker in $sample", ResponseRewriteRules.adsMayChange("timeline", b, b.size))
                assertTrue("missing combined ad marker $marker", ResponseRewriteRules.mayChange("timeline", true, false, b, b.size))
            }
            // Truncating final quote of the bare marker must not match or throw.
            val mBytes = marker.toByteArray(Charsets.US_ASCII)
            assertFalse("truncated $marker should not match", ResponseRewriteRules.adsMayChange("timeline", mBytes, mBytes.size - 1))
        }
        val qualityMarkers = listOf("\"image_versions2\"", "\"image_versions\"", "\"video_versions\"")
        for (marker in qualityMarkers) {
            val b = marker.toByteArray(Charsets.US_ASCII)
            assertTrue(ResponseRewriteRules.mayChange("timeline", false, true, b, b.size))
            assertFalse(ResponseRewriteRules.mayChange("timeline", true, false, b, b.size))
        }
        assertFalse(ResponseRewriteRules.mayChange("timeline", false, false, "\"ad_id\"".toByteArray()))
        assertTrue(ResponseRewriteRules.mayChange("tray", true, false, "{}".toByteArray()))
        assertTrue(ResponseRewriteRules.mayChange("injected_reels", true, false, "{\"reels\":{}}".toByteArray()))
        assertFalse(ResponseRewriteRules.mayChange("injected_reels", true, false, "{\"reel\":{}}".toByteArray()))
        assertTrue(ResponseRewriteRules.mayChange("async_ads", true, false, "{\"ad_media_items\":[]}".toByteArray()))
        assertTrue(ResponseRewriteRules.mayChange("async_ads", true, false, "{\"netego_media_items\":[]}".toByteArray()))
        assertFalse(ResponseRewriteRules.mayChange("timeline", true, true, "".toByteArray()))
        assertFalse(ResponseRewriteRules.mayChange("timeline", true, true, "\"a".toByteArray()))
    }

    @Test
    fun cleanFeedPrefilterCoversAllCleanFeedKeysAndRespectsBoundaries() {
        val organic = """{"feed_items":[{"media_or_ad":{"pk":"1","user":{"pk":"2"}}}]}""".toByteArray(Charsets.US_ASCII)
        assertFalse(ResponseRewriteRules.cleanFeedMayChange("timeline", organic, organic.size))
        assertFalse(ResponseRewriteRules.mayChange("timeline", stripAds = false, checkQuality = false, organic, organic.size, cleanFeed = true))

        val allKeys = AdFilter.cleanFeedKeysForTest() + listOf("inventory_source", "is_eof", "feed_recs_hide_reasons")
        assertTrue("expected comprehensive clean feed key set", allKeys.size >= 50)
        for (key in allKeys) {
            val marker = "\"$key\""
            val sample = """{"feed_items":[{$marker:{}}]}""".toByteArray(Charsets.US_ASCII)
            assertTrue(
                "missing clean feed marker $key",
                ResponseRewriteRules.mayChange("timeline", stripAds = false, checkQuality = false, sample, sample.size, cleanFeed = true)
            )
            // Non-timeline kinds must not trigger cleanFeed prefilter.
            assertFalse(
                "unexpected clean feed match on clips for $key",
                ResponseRewriteRules.mayChange("clips", stripAds = false, checkQuality = false, sample, sample.size, cleanFeed = true)
            )
            assertFalse(
                "unexpected clean feed match on explore for $key",
                ResponseRewriteRules.mayChange("explore", stripAds = false, checkQuality = false, sample, sample.size, cleanFeed = true)
            )
            // Truncating final quote of the bare marker must not match or throw.
            val bare = marker.toByteArray(Charsets.US_ASCII)
            assertFalse(
                "truncated $marker should not match",
                ResponseRewriteRules.cleanFeedMayChange("timeline", bare, bare.size - 1)
            )
        }
    }
}
