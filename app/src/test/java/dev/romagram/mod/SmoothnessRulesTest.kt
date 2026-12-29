package dev.romagram.mod

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmoothnessRulesTest {
    @Test
    fun blocksLowSurfaceFrameRatesOnly() {
        assertTrue(SmoothnessRules.shouldBlockSurfaceFrameRate(24f))
        assertTrue(SmoothnessRules.shouldBlockSurfaceFrameRate(29.97f))
        assertTrue(SmoothnessRules.shouldBlockSurfaceFrameRate(30f))
        assertTrue(SmoothnessRules.shouldBlockSurfaceFrameRate(48f))
        assertTrue(SmoothnessRules.shouldBlockSurfaceFrameRate(50f))
        assertTrue(SmoothnessRules.shouldBlockSurfaceFrameRate(60f))
        assertTrue(SmoothnessRules.shouldBlockSurfaceFrameRate(89.4f))

        assertFalse(SmoothnessRules.shouldBlockSurfaceFrameRate(0f))
        assertFalse(SmoothnessRules.shouldBlockSurfaceFrameRate(-1f))
        assertFalse(SmoothnessRules.shouldBlockSurfaceFrameRate(89.5f))
        assertFalse(SmoothnessRules.shouldBlockSurfaceFrameRate(90f))
        assertFalse(SmoothnessRules.shouldBlockSurfaceFrameRate(120f))
        assertFalse(SmoothnessRules.shouldBlockSurfaceFrameRate(Float.NaN))
        assertFalse(SmoothnessRules.shouldBlockSurfaceFrameRate(Float.POSITIVE_INFINITY))
    }

    @Test
    fun defersAutoplayDuringFastScrollUnlessForced() {
        assertFalse(SmoothnessRules.shouldDeferAutoplayForScroll(0L, isForced = false))
        assertFalse(SmoothnessRules.shouldDeferAutoplayForScroll(300L, isForced = false))
        assertFalse(SmoothnessRules.shouldDeferAutoplayForScroll(-450L, isForced = false))
        assertFalse(SmoothnessRules.shouldDeferAutoplayForScroll(450L, isForced = false))

        assertTrue(SmoothnessRules.shouldDeferAutoplayForScroll(451L, isForced = false))
        assertTrue(SmoothnessRules.shouldDeferAutoplayForScroll(-1200L, isForced = false))
        assertTrue(SmoothnessRules.shouldDeferAutoplayForScroll(7000L, isForced = false))
        assertTrue(SmoothnessRules.shouldDeferAutoplayForScroll(Long.MIN_VALUE, isForced = false))

        assertFalse(SmoothnessRules.shouldDeferAutoplayForScroll(7000L, isForced = true))
        assertFalse(SmoothnessRules.shouldDeferAutoplayForScroll(Long.MIN_VALUE, isForced = true))
    }

    @Test
    fun clampsInfiniteAndExcessiveLottieLoops() {
        assertEquals(0, SmoothnessRules.clampLottieRepeatCount(-1))
        assertEquals(0, SmoothnessRules.clampLottieRepeatCount(-5))
        assertEquals(0, SmoothnessRules.clampLottieRepeatCount(2))
        assertEquals(0, SmoothnessRules.clampLottieRepeatCount(10))
        assertEquals(0, SmoothnessRules.clampLottieRepeatCount(0))
        assertEquals(1, SmoothnessRules.clampLottieRepeatCount(1))
    }
}
