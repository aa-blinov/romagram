package dev.romagram.mod

/**
 * Zero-allocation telemetry URL classifier used on every Tigon request (X.04fl).
 * All host and path comparisons use case-insensitive index/region matching so
 * non-telemetry requests avoid lowercase() and substring() allocations.
 */
object TelemetryUrlFilter {
    private const val HOST_GOOGLE_ANALYTICS = "google-analytics.com"
    private const val HOST_APP_MEASUREMENT = "app-measurement.com"
    private const val HOST_DOT_APP_MEASUREMENT = ".app-measurement.com"
    private const val HOST_FIREBASE_LOGGING = "firebaselogging.googleapis.com"
    private const val HOST_SENTRY = "sentry.io"
    private const val HOST_DOT_SENTRY = ".sentry.io"
    private const val HOST_SUBSTR_FBPIGEON = "fbpigeon"
    private const val HOST_GRAPH_INSTAGRAM = "graph.instagram.com"
    private const val HOST_FACEBOOK = "facebook.com"
    private const val HOST_INSTAGRAM = "instagram.com"

    private const val PATH_LOGGING_EVENTS = "/logging_client_events"
    private const val PATH_PIGEON_NEST = "/pigeon_nest"
    private const val PATH_API_LOGGING_EVENTS = "/api/v1/logging_client_events"
    private const val PATH_API_PIGEON_NEST = "/api/v1/pigeon_nest"
    private const val PATH_SONAR_PROBER = "/sonar_prober"
    private const val PATH_EXTRA_DATA = "/mobile/extra_data_collector"
    private const val PATH_EXTRA_DATA_SLASH = "/mobile/extra_data_collector/"
    private const val PATH_RMD = "/rmd"
    private const val PATH_RMD_SLASH = "/rmd/"
    private const val PATH_SUBSTR_EXTRA_DATA = "extra_data_collector"

    /** Fast path for already-parsed java.net.URI components (zero allocation). */
    fun isTelemetryUri(host: String?, rawPath: String?): Boolean {
        val h = host ?: ""
        val hLen = h.length
        if (hLen > 0 && isTelemetryHost(h, 0, hLen)) return true

        val p = rawPath ?: ""
        val pLen = pathLengthWithoutQueryOrFragment(p, 0, p.length)
        if (pLen == 0) return isTelemetryPath(h, 0, hLen, "/", 0, 1)
        return isTelemetryPath(h, 0, hLen, p, 0, pLen)
    }

    /** Zero-allocation classifier for raw URL strings. */
    fun isTelemetryUrl(raw: String): Boolean {
        val len = raw.length
        if (len == 0) return false

        val schemeIdx = raw.indexOf("://")
        val authorityStart = if (schemeIdx >= 0) schemeIdx + 3 else 0

        var authorityEnd = len
        var pathStart = -1
        for (i in authorityStart until len) {
            val ch = raw[i]
            if (ch == '/') {
                authorityEnd = i
                pathStart = i
                break
            } else if (ch == '?' || ch == '#') {
                authorityEnd = i
                break
            }
        }

        // Strip userinfo (everything up to the last '@' inside authority).
        var hostStart = authorityStart
        for (i in authorityStart until authorityEnd) {
            if (raw[i] == '@') hostStart = i + 1
        }
        // Strip port (first ':' after hostStart; handle IPv6 literals gracefully).
        var hostEnd = authorityEnd
        if (hostStart < authorityEnd && raw[hostStart] == '[') {
            val closeBracket = raw.indexOf(']', hostStart + 1)
            if (closeBracket in (hostStart + 1) until authorityEnd) {
                hostEnd = closeBracket + 1
            }
        } else {
            for (i in hostStart until authorityEnd) {
                if (raw[i] == ':') {
                    hostEnd = i
                    break
                }
            }
        }

        if (hostEnd > hostStart && isTelemetryHost(raw, hostStart, hostEnd - hostStart)) {
            return true
        }

        if (pathStart < 0) {
            return isTelemetryPath(raw, hostStart, hostEnd - hostStart, "/", 0, 1)
        }
        val pathLen = pathLengthWithoutQueryOrFragment(raw, pathStart, len)
        return isTelemetryPath(raw, hostStart, hostEnd - hostStart, raw, pathStart, pathLen)
    }

    private fun isTelemetryHost(s: String, start: Int, len: Int): Boolean {
        return endsWithIgnoreCase(s, start, len, HOST_GOOGLE_ANALYTICS) ||
            equalsIgnoreCase(s, start, len, HOST_APP_MEASUREMENT) ||
            endsWithIgnoreCase(s, start, len, HOST_DOT_APP_MEASUREMENT) ||
            equalsIgnoreCase(s, start, len, HOST_FIREBASE_LOGGING) ||
            equalsIgnoreCase(s, start, len, HOST_SENTRY) ||
            endsWithIgnoreCase(s, start, len, HOST_DOT_SENTRY) ||
            containsIgnoreCase(s, start, len, HOST_SUBSTR_FBPIGEON)
    }

    private fun isTelemetryPath(
        hostSrc: String,
        hostStart: Int,
        hostLen: Int,
        pathSrc: String,
        pathStart: Int,
        pathLen: Int
    ): Boolean {
        if (equalsIgnoreCase(pathSrc, pathStart, pathLen, PATH_LOGGING_EVENTS) ||
            equalsIgnoreCase(pathSrc, pathStart, pathLen, PATH_PIGEON_NEST) ||
            equalsIgnoreCase(pathSrc, pathStart, pathLen, PATH_API_LOGGING_EVENTS) ||
            equalsIgnoreCase(pathSrc, pathStart, pathLen, PATH_API_PIGEON_NEST) ||
            equalsIgnoreCase(pathSrc, pathStart, pathLen, PATH_SONAR_PROBER) ||
            equalsIgnoreCase(pathSrc, pathStart, pathLen, PATH_EXTRA_DATA) ||
            equalsIgnoreCase(pathSrc, pathStart, pathLen, PATH_EXTRA_DATA_SLASH) ||
            startsWithIgnoreCase(pathSrc, pathStart, pathLen, PATH_EXTRA_DATA_SLASH)
        ) return true

        if (hostLen > 0) {
            if (equalsIgnoreCase(hostSrc, hostStart, hostLen, HOST_GRAPH_INSTAGRAM) &&
                (equalsIgnoreCase(pathSrc, pathStart, pathLen, PATH_RMD) ||
                    startsWithIgnoreCase(pathSrc, pathStart, pathLen, PATH_RMD_SLASH))
            ) return true

            if (endsWithIgnoreCase(hostSrc, hostStart, hostLen, HOST_FACEBOOK) &&
                (equalsIgnoreCase(pathSrc, pathStart, pathLen, PATH_LOGGING_EVENTS) ||
                    equalsIgnoreCase(pathSrc, pathStart, pathLen, PATH_PIGEON_NEST) ||
                    equalsIgnoreCase(pathSrc, pathStart, pathLen, PATH_SONAR_PROBER) ||
                    containsIgnoreCase(pathSrc, pathStart, pathLen, PATH_SUBSTR_EXTRA_DATA))
            ) return true

            if (endsWithIgnoreCase(hostSrc, hostStart, hostLen, HOST_INSTAGRAM) &&
                (equalsIgnoreCase(pathSrc, pathStart, pathLen, PATH_LOGGING_EVENTS) ||
                    equalsIgnoreCase(pathSrc, pathStart, pathLen, PATH_PIGEON_NEST) ||
                    startsWithIgnoreCase(pathSrc, pathStart, pathLen, PATH_API_LOGGING_EVENTS) ||
                    startsWithIgnoreCase(pathSrc, pathStart, pathLen, PATH_API_PIGEON_NEST) ||
                    containsIgnoreCase(pathSrc, pathStart, pathLen, PATH_SUBSTR_EXTRA_DATA) ||
                    equalsIgnoreCase(pathSrc, pathStart, pathLen, PATH_SONAR_PROBER))
            ) return true
        }
        return false
    }

    private fun pathLengthWithoutQueryOrFragment(s: String, start: Int, end: Int): Int {
        for (i in start until end) {
            val ch = s[i]
            if (ch == '?' || ch == '#') return i - start
        }
        return end - start
    }

    private fun equalsIgnoreCase(s: String, start: Int, len: Int, target: String): Boolean {
        if (len != target.length) return false
        return s.regionMatches(start, target, 0, len, ignoreCase = true)
    }

    private fun startsWithIgnoreCase(s: String, start: Int, len: Int, prefix: String): Boolean {
        val pLen = prefix.length
        if (len < pLen) return false
        return s.regionMatches(start, prefix, 0, pLen, ignoreCase = true)
    }

    private fun endsWithIgnoreCase(s: String, start: Int, len: Int, suffix: String): Boolean {
        val sufLen = suffix.length
        if (len < sufLen) return false
        return s.regionMatches(start + len - sufLen, suffix, 0, sufLen, ignoreCase = true)
    }

    private fun containsIgnoreCase(s: String, start: Int, len: Int, needle: String): Boolean {
        val nLen = needle.length
        if (nLen == 0) return true
        if (len < nLen) return false
        val last = start + len - nLen
        val firstLower = needle[0]
        for (i in start..last) {
            val c = s[i]
            if (c == firstLower || c.lowercaseChar() == firstLower) {
                if (s.regionMatches(i, needle, 0, nLen, ignoreCase = true)) return true
            }
        }
        return false
    }
}
