package com.dayone.app.domain.usecase

import com.dayone.app.domain.model.DayRecord
import com.dayone.app.domain.model.TimeSeriesMetric
import com.dayone.app.domain.model.TimeSeriesPoint
import com.dayone.app.domain.model.WeightDisplay
import java.time.LocalDate

/**
 * Builds a contiguous daily [TimeSeriesPoint] series for [TimeSeriesMetric] over a date window,
 * carrying forward prior weight measurements when charting weight.
 */
class BuildTimeSeriesUseCase(
    private val resolveWeightCarryForward: ResolveWeightCarryForwardUseCase = ResolveWeightCarryForwardUseCase(),
) {

    /**
     * Generates one [TimeSeriesPoint] per calendar day in `[startDate, endDate]`.
     *
     * Returns an empty list if [endDate] precedes [startDate].
     */
    operator fun invoke(
        metric: TimeSeriesMetric,
        startDate: LocalDate,
        endDate: LocalDate,
        records: List<DayRecord>,
        priorActualWeight: WeightDisplay?,
    ): List<TimeSeriesPoint> {
        if (endDate.isBefore(startDate)) return emptyList()

        val dates = buildDateRange(startDate, endDate)
        val recordsByDate = records.associateBy { it.date }
        val resolvedWeights = if (metric == TimeSeriesMetric.WEIGHT) {
            resolveWeightCarryForward.resolveSeries(
                dates = dates,
                recordsByDate = recordsByDate,
                priorActualWeight = priorActualWeight,
            )
        } else {
            emptyMap()
        }

        return dates.map { date ->
            val record = recordsByDate[date]
            val hasRecord = record?.hasAnyLoggedData == true
            when (metric) {
                TimeSeriesMetric.FEEDINGS -> TimeSeriesPoint(
                    date = date,
                    value = (record?.feedingSlots?.size ?: 0).toFloat(),
                    hasRecord = hasRecord,
                )

                TimeSeriesMetric.WEIGHT -> {
                    val weight = resolvedWeights[date]
                    TimeSeriesPoint(
                        date = date,
                        value = weight?.grams,
                        isCarriedForward = weight != null && !weight.isActual,
                        sourceDate = weight?.measuredOnDate,
                        hasRecord = hasRecord,
                    )
                }

                TimeSeriesMetric.SUPPLEMENT_ML -> TimeSeriesPoint(
                    date = date,
                    value = (record?.supplementMl ?: 0).toFloat(),
                    hasRecord = hasRecord,
                )

                TimeSeriesMetric.SUPPLEMENT_PER_FEEDING -> TimeSeriesPoint(
                    date = date,
                    value = record?.supplementPerFeedingMl,
                    hasRecord = hasRecord,
                )

                TimeSeriesMetric.STOOL_COUNT -> TimeSeriesPoint(
                    date = date,
                    value = (record?.stoolCount ?: 0).toFloat(),
                    hasRecord = hasRecord,
                )

                TimeSeriesMetric.URINE_COUNT -> TimeSeriesPoint(
                    date = date,
                    value = (record?.urineCount ?: 0).toFloat(),
                    hasRecord = hasRecord,
                )
            }
        }
    }

    private fun buildDateRange(startDate: LocalDate, endDate: LocalDate): List<LocalDate> {
        val dates = mutableListOf<LocalDate>()
        var cursor = startDate
        while (!cursor.isAfter(endDate)) {
            dates.add(cursor)
            cursor = cursor.plusDays(1)
        }
        return dates
    }
}
