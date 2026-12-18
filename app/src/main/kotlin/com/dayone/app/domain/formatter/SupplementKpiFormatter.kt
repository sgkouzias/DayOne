package com.dayone.app.domain.formatter

import kotlin.math.roundToInt

/**
 * Formats the "Supplement per feeding" (Συμπλήρωμα ανά θηλασμό) KPI consistently across domain and UI.
 */
object SupplementKpiFormatter {
    /** Formats [mlPerFeeding] with up to one Greek decimal digit, dropping `.0` on whole numbers. */
    fun formatValue(mlPerFeeding: Float): String {
        val tenths = (mlPerFeeding * 10f).roundToInt()
        return if (tenths % 10 == 0) {
            (tenths / 10).toString()
        } else {
            String.format(GREEK_LOCALE, "%.1f", tenths / 10f)
        }
    }

    /** Formats [mlPerFeeding] with full unit suffix (`ml / θηλασμό`). */
    fun formatWithUnit(mlPerFeeding: Float): String =
        "${formatValue(mlPerFeeding)} ml / θηλασμό"

    /** Formats [mlPerFeeding] in compact share-summary form (`ml/θηλ.`). */
    fun formatCompact(mlPerFeeding: Float): String =
        "${formatValue(mlPerFeeding)} ml/θηλ."

    /** Formats [mlPerFeeding] without internal spaces for dense calendar grid cells. */
    fun formatCalendarCell(mlPerFeeding: Float): String =
        "${formatValue(mlPerFeeding)}ml/θηλ."

    /** Formats [mlPerFeeding] as an inline care-section banner sentence. */
    fun formatInlineSummary(mlPerFeeding: Float): String =
        "${formatValue(mlPerFeeding)} ml συμπληρώματος ανά θηλασμό"
}
