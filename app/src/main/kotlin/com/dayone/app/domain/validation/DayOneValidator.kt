package com.dayone.app.domain.validation

import com.dayone.app.domain.model.DayRecord
import com.dayone.app.domain.model.FeedingSlot

enum class ValidationError {
    NEGATIVE_URINE_COUNT,
    NEGATIVE_STOOL_COUNT,
    INVALID_WEIGHT_GRAMS,
    NEGATIVE_SLOT_AMOUNT_ML,
    INVALID_TIME_MINUTES,
}

sealed interface ValidationResult {
    data object Valid : ValidationResult
    data class Invalid(val reason: ValidationError) : ValidationResult
}

/**
 * Validates user-entered feeding slots and daily care records before persistence.
 */
class DayOneValidator {

    /** Validates time-of-day bounds (`0..1439`) and non-negative supplement amount on [slot]. */
    fun validateSlotFields(slot: FeedingSlot): ValidationResult {
        if (slot.timeMinutesOfDay !in MIN_TIME_MINUTES..MAX_TIME_MINUTES) {
            return ValidationResult.Invalid(ValidationError.INVALID_TIME_MINUTES)
        }
        if (slot.amountMl != null && slot.amountMl < 0) {
            return ValidationResult.Invalid(ValidationError.NEGATIVE_SLOT_AMOUNT_ML)
        }
        return ValidationResult.Valid
    }

    /** Validates diaper counts and optional positive weight measurement on [record]. */
    fun validateDayRecord(record: DayRecord): ValidationResult {
        if (record.urineCount < 0) {
            return ValidationResult.Invalid(ValidationError.NEGATIVE_URINE_COUNT)
        }
        if (record.stoolCount < 0) {
            return ValidationResult.Invalid(ValidationError.NEGATIVE_STOOL_COUNT)
        }
        if (record.weightGrams != null && (!record.weightGrams.isFinite() || record.weightGrams <= 0f)) {
            return ValidationResult.Invalid(ValidationError.INVALID_WEIGHT_GRAMS)
        }
        return ValidationResult.Valid
    }

    companion object {
        const val MIN_TIME_MINUTES = 0
        const val MAX_TIME_MINUTES = 1439
    }
}
