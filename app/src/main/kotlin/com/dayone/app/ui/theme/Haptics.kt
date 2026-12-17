package com.dayone.app.ui.theme

import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

/**
 * Shared semantic haptic feedback definitions for tactile, sound-free interactions.
 */
object DayOneHaptics {
    val SelectionActivate: HapticFeedbackType = HapticFeedbackType.LongPress
    val SelectionTick: HapticFeedbackType = HapticFeedbackType.TextHandleMove
    val ChartScrubTick: HapticFeedbackType = HapticFeedbackType.SegmentFrequentTick
    val SegmentSwitch: HapticFeedbackType = HapticFeedbackType.SegmentTick
    val ToggleOn: HapticFeedbackType = HapticFeedbackType.ToggleOn
    val ToggleOff: HapticFeedbackType = HapticFeedbackType.ToggleOff
    val Confirm: HapticFeedbackType = HapticFeedbackType.Confirm
}

fun HapticFeedback.performSelectionActivate() {
    performHapticFeedback(DayOneHaptics.SelectionActivate)
}

fun HapticFeedback.performSelectionTick() {
    performHapticFeedback(DayOneHaptics.SelectionTick)
}

fun HapticFeedback.performChartScrubTick() {
    performHapticFeedback(DayOneHaptics.ChartScrubTick)
}

fun HapticFeedback.performSegmentSwitch() {
    performHapticFeedback(DayOneHaptics.SegmentSwitch)
}

fun HapticFeedback.performToggle(enabled: Boolean) {
    performHapticFeedback(if (enabled) DayOneHaptics.ToggleOn else DayOneHaptics.ToggleOff)
}

fun HapticFeedback.performConfirm() {
    performHapticFeedback(DayOneHaptics.Confirm)
}
