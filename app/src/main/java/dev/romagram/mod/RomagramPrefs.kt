package dev.romagram.mod

import android.content.Context
import android.content.SharedPreferences

object RomagramPrefs {
    private const val PREFS_NAME = "romagram_prefs"

    const val KEY_GHOST_LIVE = "pref_ghost_live"
    const val KEY_GHOST_STORIES = "pref_ghost_stories"
    const val KEY_GHOST_TYPING = "pref_ghost_typing"
    const val KEY_GHOST_DIRECT = "pref_ghost_direct"
    const val KEY_GHOST_SCREENSHOT = "pref_ghost_screenshot"
    const val KEY_GHOST_ONLINE = "pref_ghost_online"
    const val KEY_DISABLE_ANALYTICS = "pref_disable_analytics"
    const val KEY_REMOVE_ADS = "pref_remove_ads"
    const val KEY_HIGH_QUALITY_UPLOAD = "pref_high_quality_upload"
    const val KEY_CAROUSEL_START = "pref_carousel_start"
    const val KEY_DISABLE_SWIPE = "pref_disable_swipe"
    const val KEY_EXTERNAL_BROWSER = "pref_external_browser"
    const val KEY_LINKIFY_COMMENTS = "pref_linkify_comments"
    const val KEY_BACKGROUND_SAVER = "pref_background_saver"
    const val KEY_DISABLE_FBNS_MQTT = "pref_disable_fbns_mqtt"
    const val KEY_CLEAN_FEED = "pref_clean_feed"
    const val KEY_HIDE_META_AI = "pref_hide_meta_ai"
    const val KEY_CONFIRM_LIKE = "pref_confirm_like"
    const val KEY_CONFIRM_DIRECT_CALL = "pref_confirm_direct_call"
    const val KEY_COPY_TEXT = "pref_copy_text"
    const val KEY_HD_AVATAR = "pref_hd_avatar"
    const val KEY_DISABLE_AUTOPLAY = "pref_disable_autoplay"
    const val KEY_EXACT_TIMESTAMPS = "pref_exact_timestamps"
    const val KEY_DIRECT_ANTI_DELETE = "pref_direct_anti_delete"
    const val KEY_DIRECT_VIEW_ONCE = "pref_direct_view_once"
    const val KEY_HIGH_REFRESH_RATE = "pref_high_refresh_rate"
    const val KEY_SMOOTH_SCROLL = "pref_smooth_scroll"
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
        ToggleSpec(KEY_GHOST_LIVE, "Ghost: Live", "Hide live viewer heartbeat and live preview seen state"),
        ToggleSpec(KEY_GHOST_STORIES, "Ghost: Stories", "Block stories seen requests (media/seen)"),
        ToggleSpec(KEY_GHOST_TYPING, "Ghost: Typing", "Hide typing indicator in Direct (MQTT and HTTP)"),
        ToggleSpec(KEY_GHOST_DIRECT, "Ghost: Direct", "Hide Direct read, voice played, and visual seen/replay receipts"),
        ToggleSpec(KEY_GHOST_SCREENSHOT, "Ghost: Screenshot", "Hide screenshot notifications in Direct and Vanish mode"),
        ToggleSpec(KEY_GHOST_ONLINE, "Ghost: Online", "Hide online/active status (block DGW presence stream)"),
        ToggleSpec(KEY_DISABLE_ANALYTICS, "Disable Analytics", "Block telemetry: analytics, logging, crash pings", true),
        ToggleSpec(KEY_REMOVE_ADS, "Remove Ads", "Filter ads in feed, Stories, Reels and Explore", true),
        ToggleSpec(KEY_HIGH_QUALITY_UPLOAD, "High Quality Upload", "Force HQ upload and boost video bitrate to 12 Mbps", true),
        ToggleSpec(KEY_CAROUSEL_START, "Carousel Start First", "Always open feed carousels on slide 1"),
        ToggleSpec(KEY_DISABLE_SWIPE, "Disable Swipe Nav", "Lock horizontal swipe between feed/camera/DM"),
        ToggleSpec(KEY_EXTERNAL_BROWSER, "External Browser", "Open links in system browser instead of IAB"),
        ToggleSpec(KEY_LINKIFY_COMMENTS, "Clickable Links", "Auto-linkify URLs in TextView comments"),
        ToggleSpec(KEY_BACKGROUND_SAVER, "Background Saver", "Disable background prefetch, ML training, dumps and alarms", true),
        ToggleSpec(KEY_DISABLE_FBNS_MQTT, "Disable FBNS / MQTT", "Stop :mqtt/:fbns push daemons (use FCM on GMS devices)", false),
        ToggleSpec(KEY_CLEAN_FEED, "Clean Feed", "Hide Suggested posts, Threads cards and netego in feed", false),
        ToggleSpec(KEY_HIDE_META_AI, "Hide Meta AI", "Hide Meta AI button, ring and prompts in Search and Direct", false),
        ToggleSpec(KEY_CONFIRM_LIKE, "Confirm Like", "Ask confirmation before liking posts (tap and double-tap)", false),
        ToggleSpec(KEY_CONFIRM_DIRECT_CALL, "Confirm Direct Call", "Ask confirmation before starting audio or video calls in Direct", false),
        ToggleSpec(KEY_COPY_TEXT, "Copy Captions & Bio", "Long-press captions, comments and profile bio to copy text", false),
        ToggleSpec(KEY_HD_AVATAR, "HD Profile Picture", "Long-press a profile avatar to view and download in full HD", false),
        ToggleSpec(KEY_DISABLE_AUTOPLAY, "Disable Video Autoplay", "Stop feed videos and Reels from autoplaying while scrolling", false),
        ToggleSpec(KEY_EXACT_TIMESTAMPS, "Exact Post Dates", "Show exact date and time instead of relative timestamps", false),
        ToggleSpec(KEY_DIRECT_ANTI_DELETE, "Direct: Keep Deleted", "Keep messages unsent by others and mark them as deleted", false),
        ToggleSpec(KEY_DIRECT_VIEW_ONCE, "Direct: Unlimited View Once", "Keep disappearing photos and videos replayable and downloadable", false),
        ToggleSpec(KEY_HIGH_REFRESH_RATE, "Lock High Refresh Rate", "Keep 90/120 Hz during feed and Reels video playback", true),
        ToggleSpec(KEY_SMOOTH_SCROLL, "Smooth Scroll", "Defer video autoplay during fast fling and stop infinite Lottie loops", true),
    )

    @Volatile
    private var prefs: SharedPreferences? = null

    // Hot-path snapshot: hooks call isEnabled()/getFeedQuality() on every
    // request, touch and response chunk. Reading SharedPreferences directly on
    // each call takes a lock and map lookup in the framework; this immutable
    // snapshot is updated on init and on every write from the settings dialog.
    @Volatile
    private var enabledCache: Map<String, Boolean> = emptyMap()

    @Volatile
    private var feedQualityCache: String = FeedQuality.AUTO.key

    @Volatile
    private var feedQualityEnumCache: FeedQuality = FeedQuality.AUTO

    // Lock-free typed fields for hot hook paths.
    @JvmField @Volatile var cachedGhostLive = false
    @JvmField @Volatile var cachedGhostStories = false
    @JvmField @Volatile var cachedGhostTyping = false
    @JvmField @Volatile var cachedGhostDirect = false
    @JvmField @Volatile var cachedGhostScreenshot = false
    @JvmField @Volatile var cachedGhostOnline = false
    @JvmField @Volatile var cachedDisableAnalytics = true
    @Volatile private var cachedRemoveAds = true
    @Volatile private var cachedHighQualityUpload = true
    @Volatile private var cachedCarouselStart = false
    @Volatile private var cachedDisableSwipe = false
    @Volatile private var cachedExternalBrowser = false
    @JvmField @Volatile var cachedLinkifyComments = false
    @JvmField @Volatile var cachedBackgroundSaver = true
    @JvmField @Volatile var cachedDisableFbnsMqtt = false
    @JvmField @Volatile var cachedCleanFeed = false
    @JvmField @Volatile var cachedHideMetaAi = false
    @JvmField @Volatile var cachedConfirmLike = false
    @JvmField @Volatile var cachedConfirmDirectCall = false
    @JvmField @Volatile var cachedCopyText = false
    @JvmField @Volatile var cachedHdAvatar = false
    @JvmField @Volatile var cachedDisableAutoplay = false
    @JvmField @Volatile var cachedExactTimestamps = false
    @JvmField @Volatile var cachedDirectAntiDelete = false
    @JvmField @Volatile var cachedDirectViewOnce = false
    @JvmField @Volatile var cachedHighRefreshRate = true
    @JvmField @Volatile var cachedSmoothScroll = true

    fun init(context: Context) {
        if (prefs != null) return
        initLocked(context)
    }

    @Synchronized
    private fun initLocked(context: Context) {
        if (prefs != null) return
        val loaded = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val map = HashMap<String, Boolean>(toggles.size)
        for (spec in toggles) {
            val value = loaded.getBoolean(spec.key, spec.defaultValue)
            map[spec.key] = value
            updateTypedFlag(spec.key, value)
        }
        enabledCache = map
        val q = loaded.getString(KEY_FEED_QUALITY, FeedQuality.AUTO.key) ?: FeedQuality.AUTO.key
        val parsed = FeedQuality.fromKey(q)
        feedQualityCache = parsed.key
        feedQualityEnumCache = parsed
        // Publish prefs last so another thread that sees prefs != null also
        // sees the matching snapshot.
        prefs = loaded
    }

    private fun updateTypedFlag(key: String, value: Boolean) {
        when (key) {
            KEY_GHOST_LIVE -> cachedGhostLive = value
            KEY_GHOST_STORIES -> cachedGhostStories = value
            KEY_GHOST_TYPING -> cachedGhostTyping = value
            KEY_GHOST_DIRECT -> cachedGhostDirect = value
            KEY_GHOST_SCREENSHOT -> cachedGhostScreenshot = value
            KEY_GHOST_ONLINE -> cachedGhostOnline = value
            KEY_DISABLE_ANALYTICS -> cachedDisableAnalytics = value
            KEY_REMOVE_ADS -> cachedRemoveAds = value
            KEY_HIGH_QUALITY_UPLOAD -> cachedHighQualityUpload = value
            KEY_CAROUSEL_START -> cachedCarouselStart = value
            KEY_DISABLE_SWIPE -> cachedDisableSwipe = value
            KEY_EXTERNAL_BROWSER -> cachedExternalBrowser = value
            KEY_LINKIFY_COMMENTS -> cachedLinkifyComments = value
            KEY_BACKGROUND_SAVER -> cachedBackgroundSaver = value
            KEY_DISABLE_FBNS_MQTT -> cachedDisableFbnsMqtt = value
            KEY_CLEAN_FEED -> cachedCleanFeed = value
            KEY_HIDE_META_AI -> cachedHideMetaAi = value
            KEY_CONFIRM_LIKE -> cachedConfirmLike = value
            KEY_CONFIRM_DIRECT_CALL -> cachedConfirmDirectCall = value
            KEY_COPY_TEXT -> cachedCopyText = value
            KEY_HD_AVATAR -> cachedHdAvatar = value
            KEY_DISABLE_AUTOPLAY -> cachedDisableAutoplay = value
            KEY_EXACT_TIMESTAMPS -> cachedExactTimestamps = value
            KEY_DIRECT_ANTI_DELETE -> cachedDirectAntiDelete = value
            KEY_DIRECT_VIEW_ONCE -> cachedDirectViewOnce = value
            KEY_HIGH_REFRESH_RATE -> cachedHighRefreshRate = value
            KEY_SMOOTH_SCROLL -> cachedSmoothScroll = value
        }
    }

    fun isGhostLiveEnabled(): Boolean = cachedGhostLive
    fun isGhostStoriesEnabled(): Boolean = cachedGhostStories
    fun isGhostTypingEnabled(): Boolean = cachedGhostTyping
    fun isGhostDirectEnabled(): Boolean = cachedGhostDirect
    fun isGhostScreenshotEnabled(): Boolean = cachedGhostScreenshot
    fun isGhostOnlineEnabled(): Boolean = cachedGhostOnline
    fun isDisableAnalyticsEnabled(): Boolean = cachedDisableAnalytics
    fun isRemoveAdsEnabled(): Boolean = cachedRemoveAds
    fun isHighQualityUploadEnabled(): Boolean = cachedHighQualityUpload
    fun isCarouselStartEnabled(): Boolean = cachedCarouselStart
    fun isDisableSwipeEnabled(): Boolean = cachedDisableSwipe
    fun isExternalBrowserEnabled(): Boolean = cachedExternalBrowser
    fun isLinkifyCommentsEnabled(): Boolean = cachedLinkifyComments
    fun isBackgroundSaverEnabled(): Boolean = cachedBackgroundSaver
    fun isDisableFbnsMqttEnabled(): Boolean = cachedDisableFbnsMqtt
    fun isCleanFeedEnabled(): Boolean = cachedCleanFeed
    fun isHideMetaAiEnabled(): Boolean = cachedHideMetaAi
    fun isConfirmLikeEnabled(): Boolean = cachedConfirmLike
    fun isConfirmDirectCallEnabled(): Boolean = cachedConfirmDirectCall
    fun isCopyTextEnabled(): Boolean = cachedCopyText
    fun isHdAvatarEnabled(): Boolean = cachedHdAvatar
    fun isDisableAutoplayEnabled(): Boolean = cachedDisableAutoplay
    fun isExactTimestampsEnabled(): Boolean = cachedExactTimestamps
    fun isDirectAntiDeleteEnabled(): Boolean = cachedDirectAntiDelete
    fun isDirectViewOnceEnabled(): Boolean = cachedDirectViewOnce
    fun isHighRefreshRateEnabled(): Boolean = cachedHighRefreshRate
    fun isSmoothScrollEnabled(): Boolean = cachedSmoothScroll
    fun feedQuality(): FeedQuality = feedQualityEnumCache

    fun isEnabled(key: String, default: Boolean = false): Boolean =
        enabledCache[key] ?: default

    // Installed by the main-process hook so toggles that gate global systems
    // (TextView.setText, Activity.startActivity, ViewPager2 touch) can attach
    // their hooks only when actually enabled.
    @Volatile
    private var changeListener: ((String, Boolean) -> Unit)? = null

    fun setChangeListener(listener: ((String, Boolean) -> Unit)?) {
        changeListener = listener
    }

    fun setEnabled(key: String, value: Boolean) {
        val p = prefs ?: return
        var changed = false
        synchronized(this) {
            p.edit().putBoolean(key, value).apply()
            updateTypedFlag(key, value)
            val current = enabledCache
            if (current[key] != value) {
                val next = HashMap(current)
                next[key] = value
                enabledCache = next
                changed = true
            }
        }
        if (changed) {
            try {
                changeListener?.invoke(key, value)
            } catch (_: Throwable) {
            }
        }
    }

    fun getFeedQuality(): String = feedQualityCache

    fun setFeedQuality(value: String) {
        val p = prefs ?: return
        val parsed = FeedQuality.fromKey(value)
        synchronized(this) {
            p.edit().putString(KEY_FEED_QUALITY, parsed.key).apply()
            feedQualityCache = parsed.key
            feedQualityEnumCache = parsed
        }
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
