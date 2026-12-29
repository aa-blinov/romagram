package dev.romagram.mod

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Pure-JVM matching and formatting helpers for UX / QOL features:
 * long-press text copy, HD profile avatar detection, and exact post timestamps.
 */
object UxFeatureRules {
    private const val MIN_VALID_UNIX_SEC = 946_684_800.0 // 2000-01-01T00:00:00Z
    private const val FUTURE_SKEW_SEC = 86_400.0

    private val COPY_EXCLUDE_RES_PARTS = arrayOf(
        "button", "tab", "badge", "count", "time", "date", "pill", "action", "header_title"
    )

    private val COPY_INCLUDE_RES_PARTS = arrayOf(
        "bio", "caption", "comment", "row_feed_comment", "profile_header_full_name",
        "profile_header_business_address", "profile_bio"
    )

    private val DOT_DATE_LANGS = setOf(
        "ru", "uk", "be", "kk", "ky", "uz", "de", "fr", "es", "it", "pt", "pl", "tr", "cs", "sk", "nl"
    )

    private val formatterCache = object : ThreadLocal<Pair<String, SimpleDateFormat>>() {}

    @JvmStatic
    fun shouldAttachLongPressCopy(
        className: String,
        resEntryName: String?,
        text: CharSequence?
    ): Boolean {
        if (text == null || text.length < 3) return false
        val raw = text.toString().trim()
        if (raw.length < 3) return false
        if (className.contains("EditText") || className.contains("Button")) return false
        val resLower = resEntryName?.lowercase(Locale.US)
        if (!resLower.isNullOrEmpty()) {
            for (part in COPY_EXCLUDE_RES_PARTS) {
                if (resLower.contains(part)) return false
            }
            for (part in COPY_INCLUDE_RES_PARTS) {
                if (resLower.contains(part)) return true
            }
        }
        if (className.contains("ExpandableTextView")) return true
        if (raw.length >= 28) {
            val hasSpace = raw.any { it.isWhitespace() }
            if (hasSpace) return true
        }
        return false
    }

    @JvmStatic
    fun isProfileAvatarView(
        className: String,
        resEntryName: String?,
        parentResEntryName: String?
    ): Boolean {
        val isAvatarClass = className.contains("ReelAvatarWithBadgeView") ||
            className.contains("CircularImageView") ||
            className.contains("CornerPunchedImageView")
        if (!isAvatarClass) return false
        return matchesProfileHeaderId(resEntryName) || matchesProfileHeaderId(parentResEntryName)
    }

    private fun matchesProfileHeaderId(name: String?): Boolean {
        if (name.isNullOrEmpty()) return false
        val lower = name.lowercase(Locale.US)
        return lower.contains("profile_header") ||
            lower.contains("row_profile_header") ||
            lower.contains("avatar_on_profile")
    }

    @JvmStatic
    fun formatExactTimestamp(
        timestampSec: Double,
        nowSec: Double,
        locale: Locale,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String? {
        if (!timestampSec.isFinite() || !nowSec.isFinite()) return null
        if (timestampSec < MIN_VALID_UNIX_SEC || timestampSec > nowSec + FUTURE_SKEW_SEC) return null
        val lang = locale.language.lowercase(Locale.US)
        val pattern = if (lang in DOT_DATE_LANGS) "dd.MM.yyyy HH:mm" else "MMM d, yyyy, HH:mm"
        val cacheKey = "$pattern|${locale.toLanguageTag()}|${timeZone.id}"
        val cached = formatterCache.get()
        val sdf = if (cached != null && cached.first == cacheKey) {
            cached.second
        } else {
            SimpleDateFormat(pattern, locale).apply { this.timeZone = timeZone }
                .also { formatterCache.set(cacheKey to it) }
        }
        return sdf.format(Date((timestampSec * 1000.0).toLong()))
    }
}
