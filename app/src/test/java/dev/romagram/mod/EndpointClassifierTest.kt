package dev.romagram.mod

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class EndpointClassifierTest {
    @Test
    fun classifiesAllSevenAdEndpoints() {
        val cases = listOf(
            "/api/v1/feed/timeline" to ("timeline" to true),
            "/api/v1/feed/timeline/?reason=cold_start" to ("timeline" to true),
            "/api/v1/feed/reels_tray/" to ("tray" to true),
            "/api/v1/feed/reels_media_stream/" to ("reels_media_stream" to true),
            "/api/v1/feed/injected_reels_media/" to ("injected_reels" to true),
            "/api/v1/clips/discover/" to ("clips" to true),
            "/api/v1/discover/topical_explore/" to ("explore" to true),
            "/api/v1/ads/async_ads/" to ("async_ads" to false),
        )
        for ((path, expected) in cases) {
            val info = EndpointClassifier.classifyPath(path)
            assertEquals("path=$path adKind", expected.first, info.adKind)
            assertEquals("path=$path indexable", expected.second, info.indexable)
            assertTrue(info.isInteresting)

            val full = EndpointClassifier.classifyUrl("https://i.instagram.com$path")
            assertSame(info, full)
        }
    }

    @Test
    fun classifiesAllIndexOnlyEndpoints() {
        val paths = listOf(
            "/api/v1/feed/user/123/",
            "/api/v1/clips/user/",
            "/api/v1/discover/chaining/",
            "/api/v1/media/123/info/",
            "/api/v1/users/123/info/",
            "/api/v1/explore/topical/",
            "/api/v1/stories/123/",
            "/api/v1/tags/cat/sections/",
            "/api/v1/highlights/123/highlights_tray/",
            "/api/v1/reels/media/",
            "/api/v1/direct_v2/inbox/",
            "/api/v1/direct_v2/threads/12345/",
        )
        for (path in paths) {
            val info = EndpointClassifier.classifyPath(path)
            assertNull("path=$path should not be ad endpoint", info.adKind)
            assertTrue("path=$path should be indexable", info.indexable)
            assertSame(EndpointClassifier.EndpointInfo.INDEX_ONLY, info)
        }
    }

    @Test
    fun returnsNoneForNonApiAndIrrelevantEndpoints() {
        val paths = listOf(
            null,
            "",
            "/v/t51.2885-15/image.jpg",
            "/graphql/query",
            "/api/v1/direct_v2/threads/broadcast/activity/",
            "/api/v1/notifications/badge/",
            "/api/v1/ads/other/",
            "/api/v1/",
        )
        for (path in paths) {
            val info = EndpointClassifier.classifyPath(path)
            assertFalse("path=$path should be NONE", info.isInteresting)
            assertSame(EndpointClassifier.EndpointInfo.NONE, info)
        }
    }
}
