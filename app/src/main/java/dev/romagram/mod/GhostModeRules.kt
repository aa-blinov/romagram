package dev.romagram.mod

/**
 * Pure-JVM matching rules for Ghost Mode across REST paths, Tigon requests,
 * and Direct MutationManager (X.05kt) mutation types.
 */
object GhostModeRules {
    private val DIRECT_SEEN_MUTATIONS = setOf(
        "send_thread_seen_marker",
        "send_visual_item_seen_marker",
        "send_voice_item_seen_marker",
        "send_permanent_media_item_seen_marker",
        "send_visual_item_replayed_marker",
        "send_shh_mode_replay",
    )

    private val DIRECT_VIEW_ONCE_MUTATIONS = setOf(
        "send_visual_item_seen_marker",
        "send_visual_item_replayed_marker",
        "send_shh_mode_replay",
    )

    private val DIRECT_SCREENSHOT_MUTATIONS = setOf(
        "send_disappearing_mode_screenshot",
        "send_shh_mode_screenshot",
    )

    @JvmStatic
    fun shouldBlockDirectMutationType(
        type: String?,
        ghostDirect: Boolean,
        ghostScreenshot: Boolean,
        directViewOnce: Boolean = false,
    ): Boolean {
        if (type.isNullOrEmpty()) return false
        if (ghostDirect && type in DIRECT_SEEN_MUTATIONS) return true
        if (directViewOnce && type in DIRECT_VIEW_ONCE_MUTATIONS) return true
        if (ghostScreenshot && type in DIRECT_SCREENSHOT_MUTATIONS) return true
        return false
    }

    @JvmStatic
    fun shouldBlockRequestPath(
        path: String?,
        ghostLive: Boolean,
        ghostStories: Boolean,
        ghostDirect: Boolean,
        ghostTyping: Boolean,
        ghostScreenshot: Boolean,
    ): String? {
        if (path.isNullOrEmpty()) return null
        if (ghostLive && path.contains("heartbeat_and_get_viewer_count")) {
            return "live-heartbeat"
        }
        if (ghostStories && path.contains("media/seen")) {
            return "stories-seen"
        }
        if (ghostDirect && path.contains("visual_threads/")) {
            if (path.contains("item_seen")) return "direct-visual-seen"
            if (path.contains("item_replayed")) return "direct-visual-replay"
        }
        if (ghostTyping && path.contains("direct_v2/threads/broadcast/activity")) {
            return "direct-typing-http"
        }
        if (ghostScreenshot && path.contains("ephemeral_screenshot")) {
            return "direct-screenshot"
        }
        return null
    }
}
