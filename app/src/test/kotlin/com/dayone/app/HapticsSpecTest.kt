package com.dayone.app

import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import com.dayone.app.ui.theme.DayOneHaptics
import com.dayone.app.ui.theme.performChartScrubTick
import com.dayone.app.ui.theme.performConfirm
import com.dayone.app.ui.theme.performSegmentSwitch
import com.dayone.app.ui.theme.performSelectionActivate
import com.dayone.app.ui.theme.performSelectionTick
import com.dayone.app.ui.theme.performToggle
import org.junit.Assert.assertEquals
import org.junit.Test

class HapticsSpecTest {

    @Test
    fun `DayOneHaptics maps semantic roles to subtle Compose HapticFeedbackTypes`() {
        assertEquals(HapticFeedbackType.LongPress, DayOneHaptics.SelectionActivate)
        assertEquals(HapticFeedbackType.TextHandleMove, DayOneHaptics.SelectionTick)
        assertEquals(HapticFeedbackType.SegmentFrequentTick, DayOneHaptics.ChartScrubTick)
        assertEquals(HapticFeedbackType.SegmentTick, DayOneHaptics.SegmentSwitch)
        assertEquals(HapticFeedbackType.ToggleOn, DayOneHaptics.ToggleOn)
        assertEquals(HapticFeedbackType.ToggleOff, DayOneHaptics.ToggleOff)
        assertEquals(HapticFeedbackType.Confirm, DayOneHaptics.Confirm)
    }

    @Test
    fun `HapticFeedback helpers dispatch exact semantic haptic events`() {
        val recorded = mutableListOf<HapticFeedbackType>()
        val fakeHaptic = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                recorded += hapticFeedbackType
            }
        }

        fakeHaptic.performSelectionActivate()
        fakeHaptic.performSelectionTick()
        fakeHaptic.performChartScrubTick()
        fakeHaptic.performSegmentSwitch()
        fakeHaptic.performToggle(true)
        fakeHaptic.performToggle(false)
        fakeHaptic.performConfirm()

        assertEquals(
            listOf(
                DayOneHaptics.SelectionActivate,
                DayOneHaptics.SelectionTick,
                DayOneHaptics.ChartScrubTick,
                DayOneHaptics.SegmentSwitch,
                DayOneHaptics.ToggleOn,
                DayOneHaptics.ToggleOff,
                DayOneHaptics.Confirm,
            ),
            recorded,
        )
    }
}
