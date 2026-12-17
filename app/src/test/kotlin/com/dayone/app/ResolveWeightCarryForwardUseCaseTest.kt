package com.dayone.app

import com.dayone.app.domain.model.DayRecord
import com.dayone.app.domain.model.FeedingSlot
import com.dayone.app.domain.model.FeedingType
import com.dayone.app.domain.model.WeightDisplay
import com.dayone.app.domain.usecase.ResolveWeightCarryForwardUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ResolveWeightCarryForwardUseCaseTest {

    private val useCase = ResolveWeightCarryForwardUseCase()

    @Test
    fun `carries forward latest actual weight without mutating raw records`() {
        val d1 = LocalDate.of(2026, 12, 1)
        val d2 = LocalDate.of(2026, 12, 2)
        val d3 = LocalDate.of(2026, 12, 3)
        val d4 = LocalDate.of(2026, 12, 4)

        val rec1 = DayRecord(date = d1, weightGrams = 3200f, isActualWeightMeasurement = true)
        val rec2 = DayRecord(
            date = d2,
            weightGrams = null,
            isActualWeightMeasurement = false,
            feedingSlots = listOf(
                FeedingSlot(1L, d2, 480, FeedingType.SUPPLEMENT, amountMl = 40),
            ),
        )
        val rec4 = DayRecord(date = d4, weightGrams = 3310f, isActualWeightMeasurement = true)

        val resolved = useCase.resolveSeries(
            dates = listOf(d1, d2, d3, d4),
            recordsByDate = mapOf(d1 to rec1, d2 to rec2, d4 to rec4),
            priorActualWeight = null,
        )

        assertEquals(WeightDisplay(3200f, isActual = true, measuredOnDate = d1), resolved[d1])
        assertEquals(WeightDisplay(3200f, isActual = false, measuredOnDate = d1), resolved[d2])
        assertEquals(WeightDisplay(3200f, isActual = false, measuredOnDate = d1), resolved[d3])
        assertEquals(WeightDisplay(3310f, isActual = true, measuredOnDate = d4), resolved[d4])

        // Raw records remain untouched
        assertNull(rec2.weightGrams)
        assertFalse(rec2.isActualWeightMeasurement)
    }

    @Test
    fun `uses prior weight from before range and handles leap year transition`() {
        val priorDate = LocalDate.of(2024, 2, 25)
        val feb28 = LocalDate.of(2024, 2, 28)
        val feb29 = LocalDate.of(2024, 2, 29)
        val mar01 = LocalDate.of(2024, 3, 1)

        val mar01Record = DayRecord(date = mar01, weightGrams = 3550f, isActualWeightMeasurement = true)

        val resolved = useCase.resolveSeries(
            dates = listOf(feb28, feb29, mar01),
            recordsByDate = mapOf(mar01 to mar01Record),
            priorActualWeight = WeightDisplay(3420f, isActual = true, measuredOnDate = priorDate),
        )

        assertFalse(resolved[feb28]!!.isActual)
        assertEquals(3420f, resolved[feb28]!!.grams)
        assertEquals(priorDate, resolved[feb28]!!.measuredOnDate)

        assertFalse(resolved[feb29]!!.isActual)
        assertEquals(3420f, resolved[feb29]!!.grams)
        assertEquals(priorDate, resolved[feb29]!!.measuredOnDate)

        assertTrue(resolved[mar01]!!.isActual)
        assertEquals(3550f, resolved[mar01]!!.grams)
        assertEquals(mar01, resolved[mar01]!!.measuredOnDate)
    }

    @Test
    fun `returns null before any actual weight measurement exists`() {
        val d1 = LocalDate.of(2026, 12, 1)
        val d2 = LocalDate.of(2026, 12, 2)

        val resolved = useCase.resolveSeries(
            dates = listOf(d1, d2),
            recordsByDate = emptyMap(),
            priorActualWeight = null,
        )

        assertNull(resolved[d1])
        assertNull(resolved[d2])
    }
}
