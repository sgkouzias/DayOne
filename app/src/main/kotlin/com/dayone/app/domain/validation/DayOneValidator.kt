package com.dayone.app.domain.validation

import com.dayone.app.domain.model.DayRecord
import com.dayone.app.domain.model.FeedingSlot

enum class ValidationError {
    NEGATIVE_URINE_COUNT,
    URINE_COUNT_TOO_HIGH,
    NEGATIVE_STOOL_COUNT,
    STOOL_COUNT_TOO_HIGH,
    INVALID_WEIGHT_GRAMS,
    NEGATIVE_SLOT_AMOUNT_ML,
    SLOT_AMOUNT_ML_TOO_HIGH,
    DAILY_SUPPLEMENT_ML_TOO_HIGH,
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

    /** Validates time-of-day bounds (`0..1439`) and supplement amount (`0..500 ml`) on [slot]. */
    fun validateSlotFields(slot: FeedingSlot): ValidationResult {
        if (slot.timeMinutesOfDay !in MIN_TIME_MINUTES..MAX_TIME_MINUTES) {
            return ValidationResult.Invalid(ValidationError.INVALID_TIME_MINUTES)
        }
        val amount = slot.amountMl
        if (amount != null) {
            if (amount < MIN_SLOT_AMOUNT_ML) {
                return ValidationResult.Invalid(ValidationError.NEGATIVE_SLOT_AMOUNT_ML)
            }
            if (amount > MAX_SLOT_AMOUNT_ML) {
                return ValidationResult.Invalid(ValidationError.SLOT_AMOUNT_ML_TOO_HIGH)
            }
        }
        return ValidationResult.Valid
    }

    /** Validates the total daily supplement amount (`0..2000 ml`). */
    fun validateDailySupplementTotal(totalMl: Int): ValidationResult {
        if (totalMl < MIN_SLOT_AMOUNT_ML) {
            return ValidationResult.Invalid(ValidationError.NEGATIVE_SLOT_AMOUNT_ML)
        }
        if (totalMl > MAX_DAILY_SUPPLEMENT_ML) {
            return ValidationResult.Invalid(ValidationError.DAILY_SUPPLEMENT_ML_TOO_HIGH)
        }
        return ValidationResult.Valid
    }

    /** Validates diaper counts, optional weight (`500..25000 g`), slots, and daily supplement total on [record]. */
    fun validateDayRecord(record: DayRecord): ValidationResult {
        if (record.urineCount < MIN_DIAPER_COUNT) {
            return ValidationResult.Invalid(ValidationError.NEGATIVE_URINE_COUNT)
        }
        if (record.urineCount > MAX_DIAPER_COUNT) {
            return ValidationResult.Invalid(ValidationError.URINE_COUNT_TOO_HIGH)
        }
        if (record.stoolCount < MIN_DIAPER_COUNT) {
            return ValidationResult.Invalid(ValidationError.NEGATIVE_STOOL_COUNT)
        }
        if (record.stoolCount > MAX_DIAPER_COUNT) {
            return ValidationResult.Invalid(ValidationError.STOOL_COUNT_TOO_HIGH)
        }
        if (record.weightGrams != null &&
            (!record.weightGrams.isFinite() ||
                record.weightGrams < MIN_WEIGHT_GRAMS ||
                record.weightGrams > MAX_WEIGHT_GRAMS)
        ) {
            return ValidationResult.Invalid(ValidationError.INVALID_WEIGHT_GRAMS)
        }
        for (slot in record.feedingSlots) {
            val slotValidation = validateSlotFields(slot)
            if (slotValidation is ValidationResult.Invalid) {
                return slotValidation
            }
        }
        val totalValidation = validateDailySupplementTotal(record.supplementMl)
        if (totalValidation is ValidationResult.Invalid) {
            return totalValidation
        }
        return ValidationResult.Valid
    }

    companion object {
        const val MIN_TIME_MINUTES = 0
        const val MAX_TIME_MINUTES = 1439
        const val MIN_SLOT_AMOUNT_ML = 0
        const val MAX_SLOT_AMOUNT_ML = 500
        const val MAX_DAILY_SUPPLEMENT_ML = 2000
        const val MIN_DIAPER_COUNT = 0
        const val MAX_DIAPER_COUNT = 40
        const val MIN_WEIGHT_GRAMS = 500f
        const val MAX_WEIGHT_GRAMS = 25_000f
    }
}
