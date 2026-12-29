package dev.romagram.mod

/**
 * Zero-allocation classifier for Instagram API endpoints on the Tigon response
 * pipeline. Non-API paths (CDN images/videos, GraphQL, etc.) return NONE after
 * a single prefix/index check for "/api/v1/".
 */
object EndpointClassifier {
    private const val API_PREFIX = "/api/v1/"
    private const val API_PREFIX_LEN = 8

    data class EndpointInfo(val adKind: String?, val indexable: Boolean) {
        val isInteresting: Boolean get() = adKind != null || indexable

        companion object {
            val NONE = EndpointInfo(null, false)
            val INDEX_ONLY = EndpointInfo(null, true)
            val TIMELINE = EndpointInfo("timeline", true)
            val TRAY = EndpointInfo("tray", true)
            val REELS_MEDIA_STREAM = EndpointInfo("reels_media_stream", true)
            val INJECTED_REELS = EndpointInfo("injected_reels", true)
            val CLIPS = EndpointInfo("clips", true)
            val EXPLORE = EndpointInfo("explore", true)
            val ASYNC_ADS = EndpointInfo("async_ads", false)
        }
    }

    fun classifyPath(rawPath: String?): EndpointInfo {
        if (rawPath.isNullOrEmpty()) return EndpointInfo.NONE
        val idx = if (rawPath.startsWith(API_PREFIX)) 0 else rawPath.indexOf(API_PREFIX)
        if (idx < 0) return EndpointInfo.NONE
        return classifyAfterPrefix(rawPath, idx + API_PREFIX_LEN)
    }

    fun classifyUrl(url: String): EndpointInfo {
        if (url.isEmpty()) return EndpointInfo.NONE
        val idx = url.indexOf(API_PREFIX)
        if (idx < 0) return EndpointInfo.NONE
        return classifyAfterPrefix(url, idx + API_PREFIX_LEN)
    }

    private fun classifyAfterPrefix(s: String, start: Int): EndpointInfo {
        if (start >= s.length) return EndpointInfo.NONE
        return when (s[start]) {
            'f' -> if (s.startsWith("feed/", start)) {
                val sub = start + 5
                when {
                    s.startsWith("timeline", sub) -> EndpointInfo.TIMELINE
                    s.startsWith("reels_tray", sub) -> EndpointInfo.TRAY
                    s.startsWith("reels_media_stream", sub) -> EndpointInfo.REELS_MEDIA_STREAM
                    s.startsWith("injected_reels_media", sub) -> EndpointInfo.INJECTED_REELS
                    else -> EndpointInfo.INDEX_ONLY
                }
            } else {
                EndpointInfo.NONE
            }
            'c' -> if (s.startsWith("clips/", start)) {
                if (s.startsWith("discover", start + 6)) {
                    EndpointInfo.CLIPS
                } else {
                    EndpointInfo.INDEX_ONLY
                }
            } else {
                EndpointInfo.NONE
            }
            'd' -> if (s.startsWith("discover/", start)) {
                if (s.startsWith("topical_explore", start + 9)) {
                    EndpointInfo.EXPLORE
                } else {
                    EndpointInfo.INDEX_ONLY
                }
            } else if (s.startsWith("direct_v2/", start)) {
                val sub = start + 10
                if ((s.startsWith("threads/", sub) && !s.startsWith("threads/broadcast/", sub)) ||
                    s.startsWith("inbox/", sub)
                ) {
                    EndpointInfo.INDEX_ONLY
                } else {
                    EndpointInfo.NONE
                }
            } else {
                EndpointInfo.NONE
            }
            'a' -> if (s.startsWith("ads/async_ads", start)) {
                EndpointInfo.ASYNC_ADS
            } else {
                EndpointInfo.NONE
            }
            'm' -> if (s.startsWith("media/", start)) EndpointInfo.INDEX_ONLY else EndpointInfo.NONE
            'u' -> if (s.startsWith("users/", start)) EndpointInfo.INDEX_ONLY else EndpointInfo.NONE
            'e' -> if (s.startsWith("explore/", start)) EndpointInfo.INDEX_ONLY else EndpointInfo.NONE
            's' -> if (s.startsWith("stories/", start)) EndpointInfo.INDEX_ONLY else EndpointInfo.NONE
            't' -> if (s.startsWith("tags/", start)) EndpointInfo.INDEX_ONLY else EndpointInfo.NONE
            'h' -> if (s.startsWith("highlights/", start)) EndpointInfo.INDEX_ONLY else EndpointInfo.NONE
            'r' -> if (s.startsWith("reels/", start)) EndpointInfo.INDEX_ONLY else EndpointInfo.NONE
            else -> EndpointInfo.NONE
        }
    }
}
