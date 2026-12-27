package dev.romagram.mod

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URI

class TelemetryUrlFilterTest {
    @Test
    fun matchesTelemetryHostsCaseInsensitively() {
        val blocked = listOf(
            "https://www.google-analytics.com/collect",
            "https://SSL.GOOGLE-ANALYTICS.COM/g/collect?v=2",
            "https://app-measurement.com/a",
            "https://sub.app-measurement.com/b?x=1",
            "https://firebaselogging.googleapis.com/v0cc/log/batch",
            "https://sentry.io/api/123/store/",
            "https://o123.ingest.SENTRY.io/api/1/envelope/",
            "https://fbpigeon.instagram.com/anything",
            "https://user:pass@graph.instagram.com:443/rmd",
            "https://graph.instagram.com/rmd/status?foo=1",
        )
        for (url in blocked) {
            assertTrue("expected blocked URL: $url", TelemetryUrlFilter.isTelemetryUrl(url))
            val uri = URI.create(url)
            assertTrue("expected blocked URI: $url", TelemetryUrlFilter.isTelemetryUri(uri.host, uri.rawPath))
        }
    }

    @Test
    fun matchesTelemetryPathsAcrossHosts() {
        val blocked = listOf(
            "https://graph.instagram.com/logging_client_events",
            "https://graph.instagram.com/pigeon_nest?compressed=1",
            "https://i.instagram.com/api/v1/logging_client_events",
            "https://i.instagram.com/api/v1/logging_client_events/batch",
            "https://i.instagram.com/api/v1/pigeon_nest/v2",
            "https://graph.facebook.com/logging_client_events#frag",
            "https://rupload.facebook.com/sonar_prober",
            "https://edge.instagram.com/mobile/extra_data_collector",
            "https://edge.instagram.com/mobile/extra_data_collector/",
            "https://edge.instagram.com/mobile/extra_data_collector/v1",
            "https://b.instagram.com/foo/extra_data_collector/bar",
            "https://b.facebook.com/foo/extra_data_collector",
            "https://example.org/pigeon_nest",
            "https://example.org/sonar_prober?x=1",
        )
        for (url in blocked) {
            assertTrue("expected blocked URL: $url", TelemetryUrlFilter.isTelemetryUrl(url))
            val uri = URI.create(url)
            assertTrue("expected blocked URI: $url", TelemetryUrlFilter.isTelemetryUri(uri.host, uri.rawPath))
        }
    }

    @Test
    fun allowsFunctionalInstagramAndCdnUrls() {
        val allowed = listOf(
            "",
            "http://127.0.0.1:9/blocked",
            "https://i.instagram.com/api/v1/feed/timeline/?reason=pull_to_refresh",
            "https://i.instagram.com/api/v1/feed/reels_tray/",
            "https://i.instagram.com/api/v1/clips/discover/",
            "https://i.instagram.com/api/v1/direct_v2/inbox/",
            "https://graph.instagram.com/graphql/query",
            "https://scontent.cdninstagram.com/v/t51.2885-15/photo.jpg?stp=dst-jpg",
            "https://example.com/api/v1/feed/timeline?next=/logging_client_events",
            "https://not-app-measurement.com/api",
            "https://not-sentry.io/api",
        )
        for (url in allowed) {
            assertFalse("expected allowed URL: $url", TelemetryUrlFilter.isTelemetryUrl(url))
            if (url.isNotEmpty()) {
                val uri = URI.create(url)
                assertFalse("expected allowed URI: $url", TelemetryUrlFilter.isTelemetryUri(uri.host, uri.rawPath))
            }
        }
    }

    @Test
    fun handlesHostWithoutSchemeOrPath() {
        assertTrue(TelemetryUrlFilter.isTelemetryUrl("app-measurement.com"))
        assertTrue(TelemetryUrlFilter.isTelemetryUrl("sentry.io:443"))
        assertFalse(TelemetryUrlFilter.isTelemetryUrl("i.instagram.com"))
    }
}
