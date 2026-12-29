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
        "\"ad_preview\"",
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

    private const val QUOTE: Byte = '"'.code.toByte()
    private const val CH_A: Byte = 'a'.code.toByte()
    private const val CH_I: Byte = 'i'.code.toByte()
    private const val CH_N: Byte = 'n'.code.toByte()
    private const val CH_R: Byte = 'r'.code.toByte()
    private const val CH_S: Byte = 's'.code.toByte()
    private const val CH_V: Byte = 'v'.code.toByte()

    private val SUF_AD = "ad\"".toByteArray(Charsets.US_ASCII)
    private val SUF_AD_ID = "ad_id\"".toByteArray(Charsets.US_ASCII)
    private val SUF_AD_TAG = "ad_tag\"".toByteArray(Charsets.US_ASCII)
    private val SUF_AD_PREVIEW = "ad_preview\"".toByteArray(Charsets.US_ASCII)
    private val SUF_INJECTED = "injected\"".toByteArray(Charsets.US_ASCII)
    private val SUF_IS_AD = "is_ad\"".toByteArray(Charsets.US_ASCII)
    private val SUF_IS_SPONSORED = "is_sponsored\"".toByteArray(Charsets.US_ASCII)
    private val SUF_SPONSORED = "sponsored\"".toByteArray(Charsets.US_ASCII)
    private val SUF_STORIES_NETEGO = "stories_netego\"".toByteArray(Charsets.US_ASCII)

    private val SUF_IMAGE_VERSIONS = "image_versions\"".toByteArray(Charsets.US_ASCII)
    private val SUF_IMAGE_VERSIONS2 = "image_versions2\"".toByteArray(Charsets.US_ASCII)
    private val SUF_VIDEO_VERSIONS = "video_versions\"".toByteArray(Charsets.US_ASCII)

    private val SUF_REELS = "reels\"".toByteArray(Charsets.US_ASCII)
    private val SUF_AD_MEDIA_ITEMS = "ad_media_items\"".toByteArray(Charsets.US_ASCII)
    private val SUF_NETEGO_MEDIA_ITEMS = "netego_media_items\"".toByteArray(Charsets.US_ASCII)

    // Precomputed O(1) first-byte buckets for every Clean Feed marker key
    // checked by AdFilter.isCleanFeedJunkEntry() so zero-parse fast path stays exact.
    private val CLEAN_FEED_BUCKETS: Array<Array<ByteArray>?> = run {
        val grouped = HashMap<Int, ArrayList<ByteArray>>()
        val allKeys = LinkedHashSet<String>(AdFilter.cleanFeedKeysForTest().size + 3)
        allKeys.addAll(AdFilter.cleanFeedKeysForTest())
        allKeys.add("inventory_source")
        allKeys.add("is_eof")
        allKeys.add("feed_recs_hide_reasons")
        for (key in allKeys) {
            val suf = "$key\"".toByteArray(Charsets.US_ASCII)
            val b0 = suf[0].toInt() and 0x7f
            grouped.getOrPut(b0) { ArrayList() }.add(suf)
        }
        Array(128) { idx -> grouped[idx]?.toTypedArray() }
    }

    /**
     * Single-pass byte scanner checking active ad markers (for [kind]),
     * Clean Feed markers (for timeline), and feed-quality candidate markers in one sweep.
     */
    fun mayChange(
        kind: String?,
        stripAds: Boolean,
        checkQuality: Boolean,
        bytes: ByteArray,
        length: Int = bytes.size
    ): Boolean = mayChange(kind, stripAds, checkQuality, bytes, length, cleanFeed = false)

    fun mayChange(
        kind: String?,
        stripAds: Boolean,
        checkQuality: Boolean,
        bytes: ByteArray,
        length: Int = bytes.size,
        cleanFeed: Boolean
    ): Boolean = mayChangeRange(kind, stripAds, checkQuality, bytes, 0, minOf(length, bytes.size), cleanFeed)

    fun mayChangeRange(
        kind: String?,
        stripAds: Boolean,
        checkQuality: Boolean,
        bytes: ByteArray,
        start: Int,
        endExclusive: Int,
        cleanFeed: Boolean = false
    ): Boolean {
        if (stripAds && (kind == "tray" || kind == "reels_media_stream")) return true
        val adMode = if (stripAds) {
            when (kind) {
                "timeline", "clips", "explore" -> 1
                "injected_reels" -> 2
                "async_ads" -> 3
                else -> 0
            }
        } else {
            0
        }
        val checkCleanFeed = cleanFeed && kind == "timeline"
        if (adMode == 0 && !checkQuality && !checkCleanFeed) return false

        val from = maxOf(0, start)
        val len = minOf(endExclusive, bytes.size)
        val lastQuote = len - 3
        var i = from
        while (i <= lastQuote) {
            if (bytes[i] == QUOTE) {
                val keyStart = i + 1
                val b1 = bytes[keyStart]
                if (adMode == 1) {
                    if (b1 == CH_A) {
                        if (matchesAt(bytes, keyStart, len, SUF_AD) ||
                            matchesAt(bytes, keyStart, len, SUF_AD_ID) ||
                            matchesAt(bytes, keyStart, len, SUF_AD_TAG) ||
                            matchesAt(bytes, keyStart, len, SUF_AD_PREVIEW)
                        ) return true
                    } else if (b1 == CH_I) {
                        if (matchesAt(bytes, keyStart, len, SUF_INJECTED) ||
                            matchesAt(bytes, keyStart, len, SUF_IS_AD) ||
                            matchesAt(bytes, keyStart, len, SUF_IS_SPONSORED)
                        ) return true
                    } else if (b1 == CH_S) {
                        if (matchesAt(bytes, keyStart, len, SUF_SPONSORED) ||
                            matchesAt(bytes, keyStart, len, SUF_STORIES_NETEGO)
                        ) return true
                    }
                } else if (adMode == 2) {
                    if (b1 == CH_R && matchesAt(bytes, keyStart, len, SUF_REELS)) return true
                } else if (adMode == 3) {
                    if (b1 == CH_A && matchesAt(bytes, keyStart, len, SUF_AD_MEDIA_ITEMS)) return true
                    if (b1 == CH_N && matchesAt(bytes, keyStart, len, SUF_NETEGO_MEDIA_ITEMS)) return true
                }
                if (checkCleanFeed) {
                    val idx = b1.toInt()
                    if (idx in 0..127) {
                        val bucket = CLEAN_FEED_BUCKETS[idx]
                        if (bucket != null) {
                            for (k in bucket.indices) {
                                if (matchesAt(bytes, keyStart, len, bucket[k])) return true
                            }
                        }
                    }
                }
                if (checkQuality) {
                    if (b1 == CH_I) {
                        if (matchesAt(bytes, keyStart, len, SUF_IMAGE_VERSIONS) ||
                            matchesAt(bytes, keyStart, len, SUF_IMAGE_VERSIONS2)
                        ) return true
                    } else if (b1 == CH_V) {
                        if (matchesAt(bytes, keyStart, len, SUF_VIDEO_VERSIONS)) return true
                    }
                }
            }
            i++
        }
        return false
    }

    fun cleanFeedMayChange(kind: String?, bytes: ByteArray, length: Int = bytes.size): Boolean =
        mayChange(kind, stripAds = false, checkQuality = false, bytes = bytes, length = length, cleanFeed = true)

    fun qualityMayChange(text: String): Boolean = containsAny(text, QUALITY_MARKERS)

    fun qualityMayChange(bytes: ByteArray, length: Int = bytes.size): Boolean =
        mayChange(null, stripAds = false, checkQuality = true, bytes = bytes, length = length)

    fun adsMayChange(kind: String?, bytes: ByteArray, length: Int = bytes.size): Boolean =
        mayChange(kind, stripAds = true, checkQuality = false, bytes = bytes, length = length)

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

    private fun matchesAt(bytes: ByteArray, start: Int, len: Int, suffix: ByteArray): Boolean {
        val sLen = suffix.size
        if (start + sLen > len) return false
        var j = 1
        while (j < sLen) {
            if (bytes[start + j] != suffix[j]) return false
            j++
        }
        return true
    }

    private fun containsAny(text: String, markers: Array<String>): Boolean {
        for (marker in markers) {
            if (text.contains(marker)) return true
        }
        return false
    }
}
