package dev.romagram.mod

/**
 * Allows only server-state-mutating Quick Promotion, NDX, NUX, contact-import
 * and consent events through analytics filtering so Instagram remembers user
 * choices (for example dismissing "Set up on a new device") while continuing to
 * drop tracking, performance and impression telemetry.
 */
object AnalyticsEventFilter {
    private val EXACT_EVENTS = arrayOf(
        "qp_action",
        "qp_impression",
        "qp_exposure",
        "qp_click",
        "qp_dismiss"
    )

    private val PREFIXES = arrayOf(
        "ig_qp_",
        "ndx_",
        "ig_ndx_",
        "nux_",
        "ig_nux_",
        "ig_dynamic_onboarding",
        "contact_import_",
        "consent_",
        "ig_consent_",
        "privacy_flow_"
    )

    fun isEssentialStateEvent(eventName: String?): Boolean {
        if (eventName.isNullOrEmpty()) return false
        for (exact in EXACT_EVENTS) {
            if (eventName.equals(exact, ignoreCase = true)) return true
        }
        for (prefix in PREFIXES) {
            if (eventName.startsWith(prefix, ignoreCase = true)) return true
        }
        return false
    }
}
