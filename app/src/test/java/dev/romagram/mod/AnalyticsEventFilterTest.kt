package dev.romagram.mod

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalyticsEventFilterTest {
    @Test
    fun allowsExactQpStateEvents() {
        val allowed = listOf(
            "qp_action",
            "qp_impression",
            "qp_exposure",
            "qp_click",
            "qp_dismiss",
            "QP_ACTION",
            "Qp_Dismiss"
        )
        for (event in allowed) {
            assertTrue("Expected essential event to be allowed: $event", AnalyticsEventFilter.isEssentialStateEvent(event))
        }
    }

    @Test
    fun allowsEssentialPrefixes() {
        val allowed = listOf(
            "ig_qp_impression",
            "ig_qp_action",
            "ndx_step_complete",
            "ig_ndx_ci_entry",
            "nux_dismiss",
            "nux_screen_next_click",
            "ig_nux_step_seen",
            "ig_dynamic_onboarding_step",
            "contact_import_skipped",
            "contact_import_upload_completed",
            "consent_flow_complete",
            "ig_consent_prompt_dismiss",
            "privacy_flow_trigger",
            "NDX_STEP_SHOWN"
        )
        for (event in allowed) {
            assertTrue("Expected prefix event to be allowed: $event", AnalyticsEventFilter.isEssentialStateEvent(event))
        }
    }

    @Test
    fun dropsTelemetryAndNonMatchingEvents() {
        val dropped = listOf(
            null,
            "",
            "qp_eligibility_waterfall",
            "qp_action_extra",
            "qp_impression_debug",
            "instagram_organic_impression",
            "instagram_ad_impression",
            "video_playing",
            "scroll_perf",
            "mobile_power_stats",
            "cold_start_perf",
            "my_qp_action",
            "foo_ndx_bar",
            "foo_nux_bar",
            "logging_client_events"
        )
        for (event in dropped) {
            assertFalse("Expected telemetry event to be dropped: $event", AnalyticsEventFilter.isEssentialStateEvent(event))
        }
    }
}
