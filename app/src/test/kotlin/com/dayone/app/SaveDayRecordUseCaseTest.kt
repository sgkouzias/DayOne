package com.dayone.app

import com.dayone.app.domain.model.DayRecord
import com.dayone.app.domain.model.FeedingSlot
import com.dayone.app.domain.model.FeedingType
import com.dayone.app.domain.usecase.ManageFeedingSlotUseCase
import com.dayone.app.domain.usecase.SaveDayRecordUseCase
import com.dayone.app.domain.usecase.SaveRecordResult
import com.dayone.app.domain.validation.ValidationError
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SaveDayRecordUseCaseTest {

    private val day = LocalDate.of(2026, 12, 11)

    @Test
    fun `rejects negative urine stool and non-positive weight`() = runTest {
        val repo = FakeDayOneRepository()
        val useCase = SaveDayRecordUseCase(repo)

        assertEquals(
            SaveRecordResult.Error(ValidationError.NEGATIVE_URINE_COUNT),
            useCase(DayRecord(date = day, urineCount = -1)),
        )
        assertEquals(
            SaveRecordResult.Error(ValidationError.NEGATIVE_STOOL_COUNT),
            useCase(DayRecord(date = day, stoolCount = -1)),
        )
        assertEquals(
            SaveRecordResult.Error(ValidationError.INVALID_WEIGHT_GRAMS),
            useCase(DayRecord(date = day, weightGrams = 0f)),
        )
        assertEquals(
            SaveRecordResult.Error(ValidationError.INVALID_WEIGHT_GRAMS),
            useCase(DayRecord(date = day, weightGrams = -3200f)),
        )
    }

    @Test
    fun `sets isActualWeightMeasurement true only when positive weightGrams is provided`() = runTest {
        val repo = FakeDayOneRepository()
        val useCase = SaveDayRecordUseCase(repo)

        val resWithWeight = useCase(
            DayRecord(
                date = day,
                hasBreastMilk = true,
                urineCount = 6,
                stoolCount = 2,
                weightGrams = 3420f,
                isActualWeightMeasurement = false, // sanitized by use case
            ),
        )
        assertEquals(SaveRecordResult.Success, resWithWeight)
        val saved = repo.observeDayRecord(day).first()!!
        assertTrue(saved.isActualWeightMeasurement)
        assertEquals(3420f, saved.weightGrams)

        val nextDay = day.plusDays(1)
        val resWithoutWeight = useCase(
            DayRecord(
                date = nextDay,
                urineCount = 4,
                weightGrams = null,
                isActualWeightMeasurement = true, // sanitized by use case
            ),
        )
        assertEquals(SaveRecordResult.Success, resWithoutWeight)
        val savedNext = repo.observeDayRecord(nextDay).first()!!
        assertFalse(savedNext.isActualWeightMeasurement)
    }

    @Test
    fun `saving day record preserves derived supplementMl from existing feeding slots`() = runTest {
        val repo = FakeDayOneRepository()
        val manageSlot = ManageFeedingSlotUseCase(repo)
        val saveRecord = SaveDayRecordUseCase(repo)

        manageSlot.addSlot(
            FeedingSlot(
                dayDate = day,
                timeMinutesOfDay = 137,
                feedingType = FeedingType.SUPPLEMENT,
                amountMl = 60,
            ),
        )
        manageSlot.addSlot(
            FeedingSlot(
                dayDate = day,
                timeMinutesOfDay = 403,
                feedingType = FeedingType.MIXED,
                amountMl = 30,
            ),
        )

        val res = saveRecord(
            DayRecord(
                date = day,
                hasBreastMilk = true,
                urineCount = 4,
            ),
        )
        assertEquals(SaveRecordResult.Success, res)
        val saved = repo.observeDayRecord(day).first()!!
        assertEquals(90, saved.supplementMl)
    }
}
