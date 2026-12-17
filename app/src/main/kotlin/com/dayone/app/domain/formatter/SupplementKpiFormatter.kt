package com.dayone.app.domain.formatter

import kotlin.math.roundToInt

/**
 * Formats the "Supplement per feeding" (Συμπλήρωμα ανά θηλασμό) KPI consistently across domain and UI.
 */
object SupplementKpiFormatter {
    fun formatValue(mlPerFeeding: Float): String {
        val tenths = (mlPerFeeding * 10f).roundToInt()
        return if (tenths % 10 == 0) {
            (tenths / 10).toString()
        } else {
            String.format(GREEK_LOCALE, "%.1f", tenths / 10f)
        }
    }

    fun formatWithUnit(mlPerFeeding: Float): String =
        "${formatValue(mlPerFeeding)} ml / θηλασμό"

    fun formatCompact(mlPerFeeding: Float): String =
        "${formatValue(mlPerFeeding)} ml/θηλ."

    fun formatCalendarCell(mlPerFeeding: Float): String =
        "${formatValue(mlPerFeeding)}ml/θηλ."

    fun formatInlineSummary(mlPerFeeding: Float): String =
        "${formatValue(mlPerFeeding)} ml συμπληρώματος ανά θηλασμό"
}
