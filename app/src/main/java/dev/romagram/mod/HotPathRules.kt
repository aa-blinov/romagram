package dev.romagram.mod

import java.util.Locale

/**
 * Pure hot-path rules kept outside the Xposed hooks so they can be unit tested
 * without Android. They short-circuit expensive work on the common case while
 * preserving the exact matching behaviour of the hook implementations.
 */
object TelemetryUrlMatcher {
    // Every URL matched by isTelemetryUrl contains at least one of these
    // case-insensitive hints. Normal API/media/CDN URLs skip parsing entirely.
    private val HINTS = arrayOf(
        "logging_client_events",
        "pigeon_nest",
        "sonar_prober",
        "extra_data_collector",
        "google-analytics.com",
        "app-measurement.com",
        "firebaselogging.googleapis.com",
        "sentry.io",
        "fbpigeon",
        "graph.instagram.com"
    )

    fun couldBeTelemetry(raw: String): Boolean {
        for (hint in HINTS) {
            if (raw.contains(hint, ignoreCase = true)) return true
        }
        return false
    }

    fun isTelemetryUrl(raw: String): Boolean {
        if (raw.isEmpty()) return false
        if (!couldBeTelemetry(raw)) return false
        val lower = raw.lowercase(Locale.US)
        val schemeIdx = lower.indexOf("://")
        val rest = if (schemeIdx >= 0) lower.substring(schemeIdx + 3) else lower
        val hostPort = rest.substringBefore('/').substringBefore('?').substringBefore('#').substringAfter('@')
        val host = hostPort.substringBefore(':')
        val rawPath = if (rest.contains('/')) "/" + rest.substringAfter('/') else "/"
        val path = rawPath.substringBefore('?').substringBefore('#')
        if (host.endsWith("google-analytics.com") || host == "app-measurement.com" ||
            host.endsWith(".app-measurement.com") || host == "firebaselogging.googleapis.com" ||
            host == "sentry.io" || host.endsWith(".sentry.io") || host.contains("fbpigeon")
        ) return true
        if (path == "/logging_client_events" || path == "/pigeon_nest" ||
            path == "/api/v1/logging_client_events" || path == "/api/v1/pigeon_nest" ||
            path == "/sonar_prober" || path == "/mobile/extra_data_collector" ||
            path == "/mobile/extra_data_collector/" || path.startsWith("/mobile/extra_data_collector/")
        ) return true
        if (host == "graph.instagram.com" && (path == "/rmd" || path.startsWith("/rmd/"))) return true
        if (host.endsWith("facebook.com") &&
            (path == "/logging_client_events" || path == "/pigeon_nest" ||
                path == "/sonar_prober" || path.contains("extra_data_collector"))
        ) return true
        if (host.endsWith("instagram.com") &&
            (path == "/logging_client_events" || path == "/pigeon_nest" ||
                path.startsWith("/api/v1/logging_client_events") ||
                path.startsWith("/api/v1/pigeon_nest") || path.contains("extra_data_collector") ||
                path == "/sonar_prober")
        ) return true
        return false
    }
}

object ResponseRewriteRules {
    // JSON keys that must be present for isAdMarked()/isAdEntry() to classify
    // an item as an ad. Missing all of them means no timeline/clips/explore
    // entry can change, so JSON parsing can be skipped.
    private val AD_MARKERS = arrayOf(
        "\"product_type\"",
        "\"ad_id\"",
        "\"ad\"",
        "\"injected\"",
        "\"is_sponsored\"",
        "\"is_ad\"",
        "\"sponsored\"",
        "\"ad_tag\"",
        "\"stories_netego\""
    )

    private val QUALITY_MARKERS = arrayOf(
        "\"image_versions2\"",
        "\"image_versions\"",
        "\"video_versions\""
    )

    fun qualityMayChange(text: String): Boolean = containsAny(text, QUALITY_MARKERS)

    fun adsMayChange(kind: String?, text: String): Boolean = when (kind) {
        null -> false
        // Tray/reels filtering also removes entries with missing user or
        // filtered reel_type, so those responses always take the full parse.
        "tray", "reels_media_stream" -> true
        "timeline", "clips", "explore" -> containsAny(text, AD_MARKERS)
        "injected_reels" -> text.contains("\"reels\"")
        "async_ads" -> text.contains("\"ad_media_items\"") || text.contains("\"netego_media_items\"")
        else -> false
    }

    private fun containsAny(text: String, markers: Array<String>): Boolean {
        for (marker in markers) {
            if (text.contains(marker)) return true
        }
        return false
    }
}
