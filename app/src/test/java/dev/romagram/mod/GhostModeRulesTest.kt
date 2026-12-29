package dev.romagram.mod

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GhostModeRulesTest {
    @Test
    fun blocksDirectSeenAndReplayMutationsWhenGhostDirectEnabled() {
        val blocked = listOf(
            "send_thread_seen_marker",
            "send_visual_item_seen_marker",
            "send_voice_item_seen_marker",
            "send_permanent_media_item_seen_marker",
            "send_visual_item_replayed_marker",
            "send_shh_mode_replay",
        )
        for (type in blocked) {
            assertTrue(
                "expected $type to be blocked when ghostDirect=true",
                GhostModeRules.shouldBlockDirectMutationType(type, ghostDirect = true, ghostScreenshot = false)
            )
            assertFalse(
                "expected $type to be allowed when ghostDirect=false",
                GhostModeRules.shouldBlockDirectMutationType(type, ghostDirect = false, ghostScreenshot = true)
            )
        }
    }

    @Test
    fun blocksScreenshotMutationsOnlyWhenGhostScreenshotEnabled() {
        val blocked = listOf(
            "send_disappearing_mode_screenshot",
            "send_shh_mode_screenshot",
        )
        for (type in blocked) {
            assertTrue(
                "expected $type to be blocked when ghostScreenshot=true",
                GhostModeRules.shouldBlockDirectMutationType(type, ghostDirect = false, ghostScreenshot = true)
            )
            assertFalse(
                "expected $type to be allowed when ghostScreenshot=false",
                GhostModeRules.shouldBlockDirectMutationType(type, ghostDirect = true, ghostScreenshot = false)
            )
        }
    }

    @Test
    fun allowsOrdinaryDirectMutations() {
        for (type in listOf(null, "", "send_text_message", "send_reaction", "send_voice_media", "like_message")) {
            assertFalse(
                GhostModeRules.shouldBlockDirectMutationType(type, ghostDirect = true, ghostScreenshot = true, directViewOnce = true)
            )
        }
    }

    @Test
    fun blocksVisualSeenAndReplayWhenDirectViewOnceEnabled() {
        val viewOnceMutations = listOf(
            "send_visual_item_seen_marker",
            "send_visual_item_replayed_marker",
            "send_shh_mode_replay",
        )
        for (type in viewOnceMutations) {
            assertTrue(
                GhostModeRules.shouldBlockDirectMutationType(type, ghostDirect = false, ghostScreenshot = false, directViewOnce = true)
            )
        }
        assertFalse(
            GhostModeRules.shouldBlockDirectMutationType("send_thread_seen_marker", ghostDirect = false, ghostScreenshot = false, directViewOnce = true)
        )
    }

    @Test
    fun matchesAllGhostRequestPathsIndependently() {
        assertEquals(
            "live-heartbeat",
            GhostModeRules.shouldBlockRequestPath(
                "live/%s/heartbeat_and_get_viewer_count/",
                ghostLive = true, ghostStories = false, ghostDirect = false, ghostTyping = false, ghostScreenshot = false
            )
        )
        assertEquals(
            "stories-seen",
            GhostModeRules.shouldBlockRequestPath(
                "/api/v1/media/seen/?reel=1&live_vod=0",
                ghostLive = false, ghostStories = true, ghostDirect = false, ghostTyping = false, ghostScreenshot = false
            )
        )
        assertEquals(
            "direct-visual-seen",
            GhostModeRules.shouldBlockRequestPath(
                "direct_v2/visual_threads/12345/item_seen/",
                ghostLive = false, ghostStories = false, ghostDirect = true, ghostTyping = false, ghostScreenshot = false
            )
        )
        assertEquals(
            "direct-visual-replay",
            GhostModeRules.shouldBlockRequestPath(
                "direct_v2/visual_threads/12345/item_replayed/",
                ghostLive = false, ghostStories = false, ghostDirect = true, ghostTyping = false, ghostScreenshot = false
            )
        )
        assertEquals(
            "direct-typing-http",
            GhostModeRules.shouldBlockRequestPath(
                "direct_v2/threads/broadcast/activity/",
                ghostLive = false, ghostStories = false, ghostDirect = false, ghostTyping = true, ghostScreenshot = false
            )
        )
        assertEquals(
            "direct-screenshot",
            GhostModeRules.shouldBlockRequestPath(
                "direct_v2/threads/12345/ephemeral_screenshot/",
                ghostLive = false, ghostStories = false, ghostDirect = false, ghostTyping = false, ghostScreenshot = true
            )
        )
        assertNull(
            GhostModeRules.shouldBlockRequestPath(
                "direct_v2/threads/12345/ephemeral_screenshot/",
                ghostLive = true, ghostStories = true, ghostDirect = true, ghostTyping = true, ghostScreenshot = false
            )
        )
        assertNull(
            GhostModeRules.shouldBlockRequestPath(
                "/api/v1/feed/timeline/",
                ghostLive = true, ghostStories = true, ghostDirect = true, ghostTyping = true, ghostScreenshot = true
            )
        )
        assertNull(
            GhostModeRules.shouldBlockRequestPath(
                "",
                ghostLive = true, ghostStories = true, ghostDirect = true, ghostTyping = true, ghostScreenshot = true
            )
        )
    }
}
