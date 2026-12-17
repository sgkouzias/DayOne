package com.dayone.app

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import com.dayone.app.ui.theme.DayOneTypography
import com.dayone.app.ui.theme.GreekLineHeightStyle
import com.dayone.app.ui.theme.TABULAR_NUMBERS_FEATURE
import com.dayone.app.ui.theme.buildLabelValueText
import com.dayone.app.ui.theme.buildMetricValueUnit
import com.dayone.app.ui.theme.styleLeadingMetric
import com.dayone.app.ui.theme.styleWeightDelta
import com.dayone.app.ui.theme.styleWeightGramsAndKg
import com.dayone.app.ui.theme.tabularNumbers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TypographyStyleTest {

    @Test
    fun `all 11 DayOneTypography roles have Greek-safe lineHeight ratios and GreekLineHeightStyle`() {
        val roles: List<Pair<String, TextStyle>> = listOf(
            "headlineMedium" to DayOneTypography.headlineMedium,
            "headlineSmall" to DayOneTypography.headlineSmall,
            "titleLarge" to DayOneTypography.titleLarge,
            "titleMedium" to DayOneTypography.titleMedium,
            "titleSmall" to DayOneTypography.titleSmall,
            "bodyLarge" to DayOneTypography.bodyLarge,
            "bodyMedium" to DayOneTypography.bodyMedium,
            "bodySmall" to DayOneTypography.bodySmall,
            "labelLarge" to DayOneTypography.labelLarge,
            "labelMedium" to DayOneTypography.labelMedium,
            "labelSmall" to DayOneTypography.labelSmall,
        )

        roles.forEach { (name, style) ->
            val ratio = style.lineHeight.value / style.fontSize.value
            assertTrue(
                "$name lineHeight ratio $ratio must be >= 1.32",
                ratio >= 1.32f,
            )
            assertEquals(
                "$name must use GreekLineHeightStyle",
                GreekLineHeightStyle,
                style.lineHeightStyle,
            )
        }
    }

    @Test
    fun `tabularNumbers sets tnum fontFeatureSettings`() {
        val styled = DayOneTypography.titleMedium.tabularNumbers()
        assertEquals(TABULAR_NUMBERS_FEATURE, styled.fontFeatureSettings)
    }

    @Test
    fun `buildMetricValueUnit styles value and unit with tnum`() {
        val annotated = buildMetricValueUnit(
            value = "120",
            unit = "ml",
            valueWeight = FontWeight.Bold,
            unitWeight = FontWeight.Normal,
        )
        assertEquals("120 ml", annotated.text)
        assertSpanForSubstring(annotated, "120", FontWeight.Bold)
        assertSpanForSubstring(annotated, " ml", FontWeight.Normal)
    }

    @Test
    fun `styleLeadingMetric handles KPI, units, and non-numeric fallbacks`() {
        val kpi = styleLeadingMetric(
            text = "38,8ml/θηλ.",
            valueWeight = FontWeight.SemiBold,
            unitWeight = FontWeight.Normal,
        )
        assertEquals("38,8ml/θηλ.", kpi.text)
        assertSpanForSubstring(kpi, "38,8", FontWeight.SemiBold)
        assertSpanForSubstring(kpi, "ml/θηλ.", FontWeight.Normal)

        val noData = styleLeadingMetric("Χωρίς καταχώρηση", fallbackWeight = FontWeight.SemiBold)
        assertEquals("Χωρίς καταχώρηση", noData.text)
        assertSpanForSubstring(noData, "Χωρίς καταχώρηση", FontWeight.SemiBold)

        val dash = styleLeadingMetric("—", fallbackWeight = FontWeight.Medium)
        assertEquals("—", dash.text)
        assertSpanForSubstring(dash, "—", FontWeight.Medium)
    }

    @Test
    fun `styleWeightGramsAndKg highlights primary weight and keeps secondary kg and trailing text distinct`() {
        val weight = styleWeightGramsAndKg("3.450 g (3,45 kg)")
        assertEquals("3.450 g (3,45 kg)", weight.text)
        assertSpanForSubstring(weight, "3.450", FontWeight.Bold)
        assertSpanForSubstring(weight, " g ", FontWeight.Normal)
        assertSpanForSubstring(weight, "(3,45 kg)", FontWeight.Medium)

        val carried = styleWeightGramsAndKg("3.450 g (3,45 kg) — Δεν έχει καταχωρηθεί")
        assertEquals("3.450 g (3,45 kg) — Δεν έχει καταχωρηθεί", carried.text)
        assertSpanForSubstring(carried, "3.450", FontWeight.Bold)
        assertSpanForSubstring(carried, "(3,45 kg)", FontWeight.Medium)
        assertSpanForSubstring(carried, " — Δεν έχει καταχωρηθεί", FontWeight.Normal)
    }

    @Test
    fun `styleWeightDelta bolds delta values without bolding reference dates`() {
        val input = "+120 g από 10/12 • +250 g από γέννηση"
        val delta = styleWeightDelta(input)
        assertEquals(input, delta.text)
        assertSpanForSubstring(delta, "+120", FontWeight.Bold)
        assertSpanForSubstring(delta, " g από 10/12 • ", FontWeight.Normal)
        assertSpanForSubstring(delta, "+250", FontWeight.Bold)
        assertSpanForSubstring(delta, " g από γέννηση", FontWeight.Normal)
    }

    @Test
    fun `buildLabelValueText styles label and value with tnum`() {
        val text = buildLabelValueText("Ημέρες που βρέθηκαν: ", "14")
        assertEquals("Ημέρες που βρέθηκαν: 14", text.text)
        assertSpanForSubstring(text, "Ημέρες που βρέθηκαν: ", FontWeight.Normal)
        assertSpanForSubstring(text, "14", FontWeight.SemiBold)
    }

    private fun assertSpanForSubstring(
        annotated: AnnotatedString,
        substring: String,
        expectedWeight: FontWeight,
    ) {
        val start = annotated.text.indexOf(substring)
        assertTrue("Substring '$substring' not found in '${annotated.text}'", start >= 0)
        val end = start + substring.length
        val matchingSpan = annotated.spanStyles.firstOrNull {
            it.start == start && it.end == end
        }
        assertTrue(
            "Expected exact span [$start, $end) for '$substring', actual spans=${annotated.spanStyles}",
            matchingSpan != null,
        )
        assertEquals(expectedWeight, matchingSpan!!.item.fontWeight)
        assertEquals(TABULAR_NUMBERS_FEATURE, matchingSpan.item.fontFeatureSettings)
    }
}
