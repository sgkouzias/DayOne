package com.dayone.app

import androidx.compose.animation.core.FastOutSlowInEasing
import com.dayone.app.ui.theme.DayOneMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionSpecTest {

    @Test
    fun `DayOneMotion durations are fast, tactile, and within 100-220ms`() {
        val durations = listOf(
            "DURATION_PRESS_MS" to DayOneMotion.DURATION_PRESS_MS,
            "DURATION_FAST_MS" to DayOneMotion.DURATION_FAST_MS,
            "DURATION_MEDIUM_MS" to DayOneMotion.DURATION_MEDIUM_MS,
            "DURATION_CONTENT_MS" to DayOneMotion.DURATION_CONTENT_MS,
            "DURATION_EXIT_MS" to DayOneMotion.DURATION_EXIT_MS,
            "DURATION_ROUTE_ENTER_MS" to DayOneMotion.DURATION_ROUTE_ENTER_MS,
            "DURATION_ROUTE_EXIT_MS" to DayOneMotion.DURATION_ROUTE_EXIT_MS,
        )

        durations.forEach { (name, duration) ->
            assertTrue("$name ($duration ms) must be in 100..220ms", duration in 100..220)
        }

        assertTrue(DayOneMotion.DURATION_PRESS_MS <= DayOneMotion.DURATION_FAST_MS)
        assertTrue(DayOneMotion.DURATION_FAST_MS <= DayOneMotion.DURATION_MEDIUM_MS)
        assertTrue(DayOneMotion.DURATION_MEDIUM_MS <= DayOneMotion.DURATION_CONTENT_MS)
    }

    @Test
    fun `DayOneMotion uses FastOutSlowInEasing for restrained non-bouncy motion`() {
        assertEquals(FastOutSlowInEasing, DayOneMotion.Easing)
        assertEquals(DayOneMotion.DURATION_PRESS_MS, DayOneMotion.pressTween<Float>().durationMillis)
        assertEquals(DayOneMotion.DURATION_FAST_MS, DayOneMotion.fastTween<Float>().durationMillis)
        assertEquals(DayOneMotion.DURATION_MEDIUM_MS, DayOneMotion.mediumTween<Float>().durationMillis)
        assertEquals(DayOneMotion.DURATION_EXIT_MS, DayOneMotion.exitTween<Float>().durationMillis)
        assertEquals(DayOneMotion.DURATION_ROUTE_ENTER_MS, DayOneMotion.routeEnterTween<Float>().durationMillis)
        assertEquals(DayOneMotion.DURATION_ROUTE_EXIT_MS, DayOneMotion.routeExitTween<Float>().durationMillis)
    }
}
