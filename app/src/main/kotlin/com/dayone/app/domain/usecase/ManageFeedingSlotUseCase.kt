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

class ManageFeedingSlotUseCase(
    private val repository: DayOneRepository,
    private val validator: DayOneValidator = DayOneValidator(),
) {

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

    suspend fun updateSlot(slot: FeedingSlot): SlotResult {
        val fieldValidation = validator.validateSlotFields(slot)
        if (fieldValidation is ValidationResult.Invalid) {
            return SlotResult.Error(fieldValidation.reason)
        }
        repository.updateFeedingSlot(slot.copy(note = slot.note.trim()))
        return SlotResult.Success
    }

    suspend fun deleteSlot(slotId: Long) {
        repository.deleteFeedingSlot(slotId)
    }
}
