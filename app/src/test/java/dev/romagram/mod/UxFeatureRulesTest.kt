package dev.romagram.mod

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale
import java.util.TimeZone

class UxFeatureRulesTest {
    @Test
    fun longPressCopySelectsCaptionsCommentsAndBioOnly() {
        assertTrue(UxFeatureRules.shouldAttachLongPressCopy("com.instagram.common.ui.base.IgTextView", "caption_text", "Nice sunset!"))
        assertTrue(UxFeatureRules.shouldAttachLongPressCopy("com.instagram.common.ui.base.IgTextView", "profile_header_bio_text", "Photographer"))
        assertTrue(UxFeatureRules.shouldAttachLongPressCopy("com.instagram.common.ui.text.ExpandableTextView", null, "Bio text"))
        assertTrue(UxFeatureRules.shouldAttachLongPressCopy("com.instagram.common.ui.base.IgTextView", null, "This is a longer caption with several words in it"))

        assertFalse(UxFeatureRules.shouldAttachLongPressCopy("com.instagram.common.ui.base.IgEditText", "caption_text", "Typing..."))
        assertFalse(UxFeatureRules.shouldAttachLongPressCopy("com.instagram.common.ui.base.IgTextView", "profile_header_follow_button", "Follow"))
        assertFalse(UxFeatureRules.shouldAttachLongPressCopy("com.instagram.common.ui.base.IgTextView", "row_feed_photo_time", "3w"))
        assertFalse(UxFeatureRules.shouldAttachLongPressCopy("com.instagram.common.ui.base.IgTextView", null, "Hi"))
        assertFalse(UxFeatureRules.shouldAttachLongPressCopy("com.instagram.common.ui.base.IgTextView", null, "https://example.com/very/long/single/token/without/spaces"))
    }

    @Test
    fun detectsProfileAvatarViewsAccurately() {
        assertTrue(UxFeatureRules.isProfileAvatarView("com.instagram.reels.ui.views.reelavatar.view.shared.ReelAvatarWithBadgeView", null, "profile_header_avatar_container"))
        assertTrue(UxFeatureRules.isProfileAvatarView("com.instagram.common.ui.widget.imageview.CircularImageView", "row_profile_header_imageview", null))
        assertFalse(UxFeatureRules.isProfileAvatarView("com.instagram.common.ui.widget.imageview.CircularImageView", "row_feed_photo_profile_imageview", null))
        assertFalse(UxFeatureRules.isProfileAvatarView("com.instagram.common.ui.widget.imageview.IgImageView", "profile_header_avatar_container", null))
    }

    @Test
    fun formatsExactTimestampsAndRejectsInvalidValues() {
        val utc = TimeZone.getTimeZone("UTC")
        // 2026-01-15T14:30:00Z = 1768487400
        val ts = 1768487400.0
        val now = ts + 86_400.0 * 10
        assertEquals("15.01.2026 14:30", UxFeatureRules.formatExactTimestamp(ts, now, Locale.forLanguageTag("ru"), utc))
        assertEquals("Jan 15, 2026, 14:30", UxFeatureRules.formatExactTimestamp(ts, now, Locale.US, utc))
        assertNull(UxFeatureRules.formatExactTimestamp(Double.NaN, now, Locale.US, utc))
        assertNull(UxFeatureRules.formatExactTimestamp(100.0, now, Locale.US, utc))
        assertNull(UxFeatureRules.formatExactTimestamp(now + 100_000.0, now, Locale.US, utc))
    }
}
