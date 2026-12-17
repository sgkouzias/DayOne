package com.dayone.app.domain.usecase

import com.dayone.app.domain.model.DayRecord
import com.dayone.app.domain.model.WeightDisplay
import java.time.LocalDate

/**
 * Resolves effective display weight across dates by carrying forward the latest
 * actual measurement (`isActualWeightMeasurement == true`) without mutating raw day records.
 */
class ResolveWeightCarryForwardUseCase {

    fun resolveSeries(
        dates: List<LocalDate>,
        recordsByDate: Map<LocalDate, DayRecord>,
        priorActualWeight: WeightDisplay?,
    ): Map<LocalDate, WeightDisplay?> {
        var latestKnown: WeightDisplay? = priorActualWeight?.copy(isActual = true)
        val result = LinkedHashMap<LocalDate, WeightDisplay?>(dates.size)

        for (date in dates) {
            val actualDisplay = recordsByDate[date]?.actualWeightDisplay
            if (actualDisplay != null) {
                latestKnown = actualDisplay
                result[date] = actualDisplay
            } else {
                result[date] = latestKnown?.copy(isActual = false)
            }
        }
        return result
    }

    fun resolveForDay(
        record: DayRecord?,
        priorActualWeight: WeightDisplay?,
    ): WeightDisplay? =
        record?.actualWeightDisplay ?: priorActualWeight?.copy(isActual = false)
}
