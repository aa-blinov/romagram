package dev.romagram.mod

import android.content.Context
import android.content.SharedPreferences

object RomagramPrefs {
    private const val PREFS_NAME = "romagram_prefs"

    const val KEY_GHOST_LIVE = "pref_ghost_live"
    const val KEY_GHOST_STORIES = "pref_ghost_stories"
    const val KEY_GHOST_TYPING = "pref_ghost_typing"
    const val KEY_GHOST_DIRECT = "pref_ghost_direct"
    const val KEY_DISABLE_ANALYTICS = "pref_disable_analytics"
    const val KEY_REMOVE_ADS = "pref_remove_ads"
    const val KEY_HIGH_QUALITY_UPLOAD = "pref_high_quality_upload"
    const val KEY_CAROUSEL_START = "pref_carousel_start"
    const val KEY_DISABLE_SWIPE = "pref_disable_swipe"
    const val KEY_EXTERNAL_BROWSER = "pref_external_browser"
    const val KEY_LINKIFY_COMMENTS = "pref_linkify_comments"
    const val KEY_FEED_QUALITY = "pref_feed_quality"

    const val KEY_CACHE_VERSION = "dexkit_cache_version_v2"
    const val KEY_CACHE_PREFIX = "dexkit_target_v2_"

    data class ToggleSpec(
        val key: String,
        val title: String,
        val summary: String,
        val defaultValue: Boolean = false
    )

    val toggles: List<ToggleSpec> = listOf(
        ToggleSpec(KEY_GHOST_LIVE, "Ghost: Live", "Hide viewer heartbeat in live broadcasts"),
        ToggleSpec(KEY_GHOST_STORIES, "Ghost: Stories", "Block stories seen requests (media/seen)"),
        ToggleSpec(KEY_GHOST_TYPING, "Ghost: Typing", "Hide typing indicator in Direct (indicate_activity)"),
        ToggleSpec(KEY_GHOST_DIRECT, "Ghost: Direct", "Suppress Direct read receipts"),
        ToggleSpec(KEY_DISABLE_ANALYTICS, "Disable Analytics", "Block telemetry: analytics, logging, crash pings", true),
        ToggleSpec(KEY_REMOVE_ADS, "Remove Ads", "Filter ads in feed, Stories, Reels and Explore", true),
        ToggleSpec(KEY_HIGH_QUALITY_UPLOAD, "High Quality Upload", "Force HQ upload and boost video bitrate to 12 Mbps", true),
        ToggleSpec(KEY_CAROUSEL_START, "Carousel Start First", "Always open feed carousels on slide 1 (pending hook)"),
        ToggleSpec(KEY_DISABLE_SWIPE, "Disable Swipe Nav", "Lock horizontal swipe between feed/camera/DM"),
        ToggleSpec(KEY_EXTERNAL_BROWSER, "External Browser", "Open links in system browser instead of IAB"),
        ToggleSpec(KEY_LINKIFY_COMMENTS, "Clickable Links", "Auto-linkify URLs in TextView comments"),
    )

    @Volatile
    private var prefs: SharedPreferences? = null

    @Synchronized
    fun init(context: Context) {
        if (prefs == null) {
            prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        }
    }

    fun isEnabled(key: String, default: Boolean = false): Boolean =
        prefs?.getBoolean(key, default) ?: default

    fun setEnabled(key: String, value: Boolean) {
        prefs?.edit()?.putBoolean(key, value)?.apply()
    }

    fun getFeedQuality(): String = prefs?.getString(KEY_FEED_QUALITY, FeedQuality.AUTO.key) ?: FeedQuality.AUTO.key

    fun setFeedQuality(value: String) {
        prefs?.edit()?.putString(KEY_FEED_QUALITY, value)?.apply()
    }

    fun getCachedVersion(): Long = prefs?.getLong(KEY_CACHE_VERSION, -1L) ?: -1L

    fun setCachedVersion(version: Long) {
        prefs?.edit()?.putLong(KEY_CACHE_VERSION, version)?.apply()
    }

    fun getCachedTarget(name: String): Set<String>? =
        prefs?.getStringSet(KEY_CACHE_PREFIX + name, null)

    fun setCachedTarget(name: String, descriptors: Set<String>) {
        prefs?.edit()?.putStringSet(KEY_CACHE_PREFIX + name, descriptors)?.apply()
    }

    fun clearDexCache() {
        val p = prefs ?: return
        val ed = p.edit()
        p.all.keys.filter { it.startsWith(KEY_CACHE_PREFIX) || it == KEY_CACHE_VERSION }
            .forEach { ed.remove(it) }
        ed.apply()
    }
}
