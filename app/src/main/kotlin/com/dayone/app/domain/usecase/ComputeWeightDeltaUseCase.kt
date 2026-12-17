package com.dayone.app.domain.usecase

import com.dayone.app.domain.model.DayRecord
import com.dayone.app.domain.model.WeightDeltaSummary
import com.dayone.app.domain.model.WeightDisplay
import kotlin.math.roundToInt

/**
 * Computes before/after weight differences exclusively from actual weight measurements
 * (`isActualWeightMeasurement == true`), avoiding false deltas on carry-forward days.
 */
class ComputeWeightDeltaUseCase {

    fun computeForActualDay(
        record: DayRecord?,
        priorActualWeight: WeightDisplay?,
        birthActualWeight: WeightDisplay?,
    ): WeightDeltaSummary? {
        val currentGrams = record?.weightGrams
        if (record == null || !record.isActualWeightMeasurement || currentGrams == null) {
            return null
        }

        val validPrior = priorActualWeight?.takeIf {
            it.isActual && it.measuredOnDate.isBefore(record.date)
        }
        val validBirth = birthActualWeight?.takeIf {
            it.isActual && it.measuredOnDate.isBefore(record.date)
        }

        val currentRounded = currentGrams.roundToInt()
        val deltaFromPrevious = validPrior?.let { currentRounded - it.grams.roundToInt() }
        val deltaFromBirth = validBirth?.let { currentRounded - it.grams.roundToInt() }

        if (deltaFromPrevious == null && deltaFromBirth == null) {
            return null
        }

        return WeightDeltaSummary(
            currentWeightGrams = currentGrams,
            currentDate = record.date,
            previousActualWeightGrams = validPrior?.grams,
            previousActualDate = validPrior?.measuredOnDate,
            deltaFromPreviousGrams = deltaFromPrevious,
            birthWeightGrams = validBirth?.grams,
            birthDate = validBirth?.measuredOnDate,
            deltaFromBirthGrams = deltaFromBirth,
        )
    }

    fun computeForLatestActualInPeriod(
        records: List<DayRecord>,
        priorActualBeforePeriod: WeightDisplay?,
        birthActualWeight: WeightDisplay?,
    ): WeightDeltaSummary? {
        val actuals = records
            .filter { it.actualWeightDisplay != null }
            .sortedBy { it.date }

        if (actuals.isEmpty()) return null

        val latest = actuals.last()
        val previousActual = actuals
            .dropLast(1)
            .lastOrNull()
            ?.actualWeightDisplay
            ?: priorActualBeforePeriod

        return computeForActualDay(
            record = latest,
            priorActualWeight = previousActual,
            birthActualWeight = birthActualWeight,
        )
    }
}
