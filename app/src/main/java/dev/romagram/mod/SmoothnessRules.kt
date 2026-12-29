package dev.romagram.mod

import kotlin.math.abs

/**
 * Pure-JVM rules for display refresh-rate protection, scroll-gated video
 * autoplay deferral, and decorative Lottie loop clamping.
 */
object SmoothnessRules {
    const val HIGH_REFRESH_MIN_HZ = 89.5f
    const val SMOOTH_SCROLL_MAX_VELOCITY_PX_PER_SEC = 450L

    /**
     * Blocks low frame-rate hints (24/25/30/48/50/60 Hz) from downgrading a
     * 90/120 Hz display during feed/Reels video playback, while allowing 0f
     * (clear hint) and high refresh hints (>= 89.5 Hz).
     */
    @JvmStatic
    fun shouldBlockSurfaceFrameRate(frameRate: Float): Boolean {
        if (!frameRate.isFinite()) return false
        return frameRate > 0f && frameRate < HIGH_REFRESH_MIN_HZ
    }

    /**
     * Defers automatic feed video startup while the user is actively flinging
     * or scrolling faster than [SMOOTH_SCROLL_MAX_VELOCITY_PX_PER_SEC].
     * Explicit/forced play requests (e.g. manual tap) are never blocked.
     */
    @JvmStatic
    fun shouldDeferAutoplayForScroll(velocityPxPerSec: Long, isForced: Boolean): Boolean {
        if (isForced) return false
        if (velocityPxPerSec == Long.MIN_VALUE) return true
        return abs(velocityPxPerSec) > SMOOTH_SCROLL_MAX_VELOCITY_PX_PER_SEC
    }

    /**
     * Clamps infinite (-1) and excessive (> 1) decorative Lottie animation loops
     * so they play once instead of ticking Choreographer/vsync forever.
     */
    @JvmStatic
    fun clampLottieRepeatCount(repeatCount: Int): Int {
        return if (repeatCount < 0 || repeatCount > 1) 0 else repeatCount
    }
}
