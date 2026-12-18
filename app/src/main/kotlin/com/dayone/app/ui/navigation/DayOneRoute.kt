package com.dayone.app.ui.navigation

import java.time.LocalDate
import java.time.YearMonth

sealed interface DayOneRoute {
    data object Welcome : DayOneRoute
    data object Calendar : DayOneRoute
    data class BabyProfile(
        val isOnboarding: Boolean = false,
        val sessionId: Long = System.nanoTime(),
    ) : DayOneRoute
    data class DayEntry(
        val date: LocalDate,
        val sessionId: Long = System.nanoTime(),
    ) : DayOneRoute
    data class TimeSeries(val referenceMonth: YearMonth) : DayOneRoute
    data object GoogleSheetsSync : DayOneRoute
}
