package com.dayone.app

import com.dayone.app.domain.model.DayRecord
import com.dayone.app.domain.model.FeedingSlot
import com.dayone.app.domain.model.FeedingType
import com.dayone.app.domain.model.TimeSeriesMetric
import com.dayone.app.domain.model.WeightDisplay
import com.dayone.app.domain.usecase.BuildTimeSeriesUseCase
import com.dayone.app.ui.timeseries.selectNonOverlappingXAxisLabels
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class BuildTimeSeriesUseCaseTest {

    private val useCase = BuildTimeSeriesUseCase()

    @Test
    fun `computes all 6 metrics accurately across active and empty days`() {
        val d1 = LocalDate.of(2026, 12, 1)
        val d2 = LocalDate.of(2026, 12, 2)
        val d3 = LocalDate.of(2026, 12, 3)

        val records = listOf(
            DayRecord(
                date = d1,
                hasBreastMilk = true,
                urineCount = 5,
                stoolCount = 2,
                weightGrams = 3300f,
                isActualWeightMeasurement = true,
                feedingSlots = listOf(
                    FeedingSlot(1L, d1, 120, FeedingType.BREAST),
                    FeedingSlot(2L, d1, 300, FeedingType.MIXED, amountMl = 30),
                    FeedingSlot(3L, d1, 540, FeedingType.SUPPLEMENT, amountMl = 30),
                ),
            ),
            // d2 intentionally empty
            DayRecord(
                date = d3,
                hasBreastMilk = true,
                urineCount = 7,
                stoolCount = 3,
                weightGrams = 3380f,
                isActualWeightMeasurement = true,
                feedingSlots = listOf(
                    FeedingSlot(4L, d3, 90, FeedingType.MIXED, amountMl = 45),
                ),
            ),
        )

        val feedings = useCase(TimeSeriesMetric.FEEDINGS, d1, d3, records, null)
        assertEquals(listOf(3f, 0f, 1f), feedings.map { it.value })

        val supplement = useCase(TimeSeriesMetric.SUPPLEMENT_ML, d1, d3, records, null)
        assertEquals(listOf(60f, 0f, 45f), supplement.map { it.value })

        val supplementPerFeeding = useCase(TimeSeriesMetric.SUPPLEMENT_PER_FEEDING, d1, d3, records, null)
        assertEquals(listOf(20f, null, 45f), supplementPerFeeding.map { it.value })

        val stools = useCase(TimeSeriesMetric.STOOL_COUNT, d1, d3, records, null)
        assertEquals(listOf(2f, 0f, 3f), stools.map { it.value })

        val urines = useCase(TimeSeriesMetric.URINE_COUNT, d1, d3, records, null)
        assertEquals(listOf(5f, 0f, 7f), urines.map { it.value })

        val weight = useCase(TimeSeriesMetric.WEIGHT, d1, d3, records, null)
        assertEquals(listOf(3300f, 3300f, 3380f), weight.map { it.value })
        assertFalse(weight[0].isCarriedForward)
        assertTrue(weight[1].isCarriedForward)
        assertEquals(d1, weight[1].sourceDate)
        assertFalse(weight[2].isCarriedForward)
        assertEquals(d3, weight[2].sourceDate)
    }

    @Test
    fun `carries forward weight from prior measurement before start of series`() {
        val prior = LocalDate.of(2026, 11, 28)
        val d1 = LocalDate.of(2026, 12, 1)
        val d2 = LocalDate.of(2026, 12, 2)

        val series = useCase(
            metric = TimeSeriesMetric.WEIGHT,
            startDate = d1,
            endDate = d2,
            records = emptyList(),
            priorActualWeight = WeightDisplay(3150f, isActual = true, measuredOnDate = prior),
        )

        assertEquals(2, series.size)
        assertEquals(3150f, series[0].value)
        assertTrue(series[0].isCarriedForward)
        assertEquals(prior, series[0].sourceDate)
    }

    @Test
    fun `handles months with 28 29 30 and 31 days smoothly`() {
        val months = listOf(
            YearMonth.of(2025, 2) to 28,
            YearMonth.of(2024, 2) to 29,
            YearMonth.of(2026, 4) to 30,
            YearMonth.of(2026, 12) to 31,
        )

        months.forEach { (ym, expectedDays) ->
            val points = useCase(
                metric = TimeSeriesMetric.FEEDINGS,
                startDate = ym.atDay(1),
                endDate = ym.atEndOfMonth(),
                records = emptyList(),
                priorActualWeight = null,
            )
            assertEquals(expectedDays, points.size)
            assertTrue(points.all { it.value == 0f && !it.hasRecord })
        }

        val emptyWeight = useCase(
            metric = TimeSeriesMetric.WEIGHT,
            startDate = LocalDate.of(2025, 2, 1),
            endDate = LocalDate.of(2025, 2, 28),
            records = emptyList(),
            priorActualWeight = null,
        )
        assertEquals(28, emptyWeight.size)
        assertTrue(emptyWeight.all { it.value == null })
        assertNull(emptyWeight.first().sourceDate)
    }

    @Test
    fun `supplement per feeding returns null for zero feedings and zero ml days without NaN`() {
        val d1 = LocalDate.of(2026, 12, 1)
        val d2 = LocalDate.of(2026, 12, 2)
        val d3 = LocalDate.of(2026, 12, 3)

        val records = listOf(
            // >0 feedings, 0 ml supplement
            DayRecord(
                date = d1,
                hasBreastMilk = true,
                feedingSlots = listOf(
                    FeedingSlot(1L, d1, 120, FeedingType.BREAST),
                    FeedingSlot(2L, d1, 300, FeedingType.BREAST),
                ),
            ),
            // d2 missing -> 0 feedings, 0 ml
            // d3 -> 4 feedings, 90 ml -> 22.5f
            DayRecord(
                date = d3,
                hasBreastMilk = true,
                feedingSlots = listOf(
                    FeedingSlot(3L, d3, 60, FeedingType.MIXED, amountMl = 30),
                    FeedingSlot(4L, d3, 240, FeedingType.BREAST),
                    FeedingSlot(5L, d3, 420, FeedingType.MIXED, amountMl = 60),
                    FeedingSlot(6L, d3, 600, FeedingType.BREAST),
                ),
            ),
        )

        val series = useCase(TimeSeriesMetric.SUPPLEMENT_PER_FEEDING, d1, d3, records, null)
        assertEquals(3, series.size)
        assertEquals(d1, series[0].date)
        assertNull(series[0].value)
        assertTrue(series[0].hasRecord)
        assertEquals(d2, series[1].date)
        assertNull(series[1].value)
        assertFalse(series[1].hasRecord)
        assertEquals(d3, series[2].date)
        assertEquals(22.5f, series[2].value!!, 0.001f)
    }

    @Test
    fun `selectNonOverlappingXAxisLabels spaces ticks evenly and prevents adjacent label overlap`() {
        val labelWidth = 60f
        val minGap = 16f
        val leftPad = 96f
        val rightPad = 32f
        val canvasWidth = 720f
        val chartWidth = canvasWidth - leftPad - rightPad

        // 14 days (e.g. 03/12..16/12): must NOT draw 12 (15/12) and 13 (16/12) side-by-side
        val labels14 = selectNonOverlappingXAxisLabels(
            totalCount = 14,
            leftPad = leftPad,
            chartWidth = chartWidth,
            canvasWidth = canvasWidth,
            labelWidthAt = { labelWidth },
            minGapPx = minGap,
        )
        assertEquals(listOf(0, 3, 7, 10, 13), labels14.map { it.index })
        labels14.zipWithNext { prev, next ->
            assertTrue(
                "Expected non-overlapping gap between ${prev.index} and ${next.index}",
                next.leftX >= prev.leftX + labelWidth + minGap,
            )
        }

        // 7 days: symmetric 4 ticks
        val labels7 = selectNonOverlappingXAxisLabels(
            totalCount = 7,
            leftPad = leftPad,
            chartWidth = chartWidth,
            canvasWidth = canvasWidth,
            labelWidthAt = { labelWidth },
            minGapPx = minGap,
        )
        assertEquals(listOf(0, 2, 4, 6), labels7.map { it.index })
        labels7.zipWithNext { prev, next ->
            assertTrue(next.leftX >= prev.leftX + labelWidth + minGap)
        }

        // 30 and 31 days: non-overlapping
        listOf(30, 31).forEach { count ->
            val labels = selectNonOverlappingXAxisLabels(
                totalCount = count,
                leftPad = leftPad,
                chartWidth = chartWidth,
                canvasWidth = canvasWidth,
                labelWidthAt = { labelWidth },
                minGapPx = minGap,
            )
            assertEquals(0, labels.first().index)
            assertEquals(count - 1, labels.last().index)
            labels.zipWithNext { prev, next ->
                assertTrue(next.leftX >= prev.leftX + labelWidth + minGap)
            }
        }

        // Narrow canvas with wide labels drops interior labels instead of overlapping
        val narrowLabels = selectNonOverlappingXAxisLabels(
            totalCount = 14,
            leftPad = leftPad,
            chartWidth = 220f,
            canvasWidth = leftPad + 220f + rightPad,
            labelWidthAt = { 90f },
            minGapPx = 16f,
        )
        assertEquals(listOf(0, 13), narrowLabels.map { it.index })
        narrowLabels.zipWithNext { prev, next ->
            assertTrue(next.leftX >= prev.leftX + 90f + 16f)
        }
    }
}
