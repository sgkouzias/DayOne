package com.dayone.app.domain.usecase

import com.dayone.app.domain.model.FeedingSlot
import com.dayone.app.domain.repository.DayOneRepository
import com.dayone.app.domain.validation.DayOneValidator
import com.dayone.app.domain.validation.ValidationError
import com.dayone.app.domain.validation.ValidationResult

sealed interface SlotResult {
    data object Success : SlotResult
    data class Error(val error: ValidationError) : SlotResult
}

/**
 * Validates, trims notes, and persists feeding-slot additions, edits, and deletions.
 */
class ManageFeedingSlotUseCase(
    private val repository: DayOneRepository,
    private val validator: DayOneValidator = DayOneValidator(),
) {

    /** Validates [slot], appends it after existing slots for the day, and saves it. */
    suspend fun addSlot(slot: FeedingSlot): SlotResult {
        val fieldValidation = validator.validateSlotFields(slot)
        if (fieldValidation is ValidationResult.Invalid) {
            return SlotResult.Error(fieldValidation.reason)
        }

        val currentCount = repository.getSlotCountForDay(slot.dayDate)

        repository.addFeedingSlot(
            slot.copy(
                note = slot.note.trim(),
                orderIndex = currentCount,
            ),
        )
        return SlotResult.Success
    }

    /** Validates [slot] and updates its stored values while preserving its day and order. */
    suspend fun updateSlot(slot: FeedingSlot): SlotResult {
        val fieldValidation = validator.validateSlotFields(slot)
        if (fieldValidation is ValidationResult.Invalid) {
            return SlotResult.Error(fieldValidation.reason)
        }
        repository.updateFeedingSlot(slot.copy(note = slot.note.trim()))
        return SlotResult.Success
    }

    /** Deletes the feeding slot identified by [slotId] and resyncs the day's supplement total. */
    suspend fun deleteSlot(slotId: Long) {
        repository.deleteFeedingSlot(slotId)
    }
}
