package com.dayone.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp

/** OpenType feature tag enabling fixed-width tabular numerals for aligned metrics. */
const val TABULAR_NUMBERS_FEATURE = "tnum"

val GreekLineHeightStyle = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.None,
)

fun TextStyle.tabularNumbers(): TextStyle = copy(fontFeatureSettings = TABULAR_NUMBERS_FEATURE)

val DayOneTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.2).sp,
        lineHeightStyle = GreekLineHeightStyle,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 29.sp,
        letterSpacing = (-0.15).sp,
        lineHeightStyle = GreekLineHeightStyle,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 28.sp,
        lineHeightStyle = GreekLineHeightStyle,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        lineHeightStyle = GreekLineHeightStyle,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        lineHeightStyle = GreekLineHeightStyle,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        lineHeightStyle = GreekLineHeightStyle,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp,
        lineHeightStyle = GreekLineHeightStyle,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp,
        lineHeight = 19.sp,
        lineHeightStyle = GreekLineHeightStyle,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        lineHeightStyle = GreekLineHeightStyle,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 18.sp,
        lineHeightStyle = GreekLineHeightStyle,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        lineHeightStyle = GreekLineHeightStyle,
    ),
)

private val leadingNumberRegex = Regex("""^[+-]?\d+(?:[.,]\d+)*""")
private val weightDeltaNumberRegex = Regex("""(?:^|(?<=• ))[+-]?\d+(?:[.,]\d+)*""")

fun buildMetricValueUnit(
    value: String,
    unit: String,
    valueWeight: FontWeight = FontWeight.Bold,
    unitWeight: FontWeight = FontWeight.Normal,
    unitColor: Color = Color.Unspecified,
    separator: String = " ",
): AnnotatedString = buildAnnotatedString {
    withStyle(SpanStyle(fontWeight = valueWeight, fontFeatureSettings = TABULAR_NUMBERS_FEATURE)) {
        append(value)
    }
    if (unit.isNotEmpty()) {
        withStyle(
            SpanStyle(
                fontWeight = unitWeight,
                color = unitColor,
                fontFeatureSettings = TABULAR_NUMBERS_FEATURE,
            ),
        ) {
            append(separator)
            append(unit)
        }
    }
}

fun styleLeadingMetric(
    text: String,
    valueWeight: FontWeight = FontWeight.Bold,
    unitWeight: FontWeight = FontWeight.Normal,
    unitColor: Color = Color.Unspecified,
    fallbackWeight: FontWeight = FontWeight.SemiBold,
): AnnotatedString = buildAnnotatedString {
    val match = leadingNumberRegex.find(text)
    if (match == null) {
        withStyle(SpanStyle(fontWeight = fallbackWeight, fontFeatureSettings = TABULAR_NUMBERS_FEATURE)) {
            append(text)
        }
    } else {
        val numberPart = match.value
        val restPart = text.substring(match.range.last + 1)
        withStyle(SpanStyle(fontWeight = valueWeight, fontFeatureSettings = TABULAR_NUMBERS_FEATURE)) {
            append(numberPart)
        }
        if (restPart.isNotEmpty()) {
            withStyle(
                SpanStyle(
                    fontWeight = unitWeight,
                    color = unitColor,
                    fontFeatureSettings = TABULAR_NUMBERS_FEATURE,
                ),
            ) {
                append(restPart)
            }
        }
    }
}

fun styleWeightGramsAndKg(
    text: String,
    primaryWeight: FontWeight = FontWeight.Bold,
    unitWeight: FontWeight = FontWeight.Normal,
    secondaryWeight: FontWeight = FontWeight.Medium,
): AnnotatedString {
    val openParen = text.indexOf('(')
    val closeParen = if (openParen >= 0) text.indexOf(')', startIndex = openParen + 1) else -1
    if (openParen < 0 || closeParen < 0) {
        return styleLeadingMetric(
            text = text,
            valueWeight = primaryWeight,
            unitWeight = unitWeight,
        )
    }
    val primaryPart = text.substring(0, openParen)
    val parenPart = text.substring(openParen, closeParen + 1)
    val trailingPart = text.substring(closeParen + 1)
    return buildAnnotatedString {
        append(
            styleLeadingMetric(
                text = primaryPart,
                valueWeight = primaryWeight,
                unitWeight = unitWeight,
            ),
        )
        withStyle(SpanStyle(fontWeight = secondaryWeight, fontFeatureSettings = TABULAR_NUMBERS_FEATURE)) {
            append(parenPart)
        }
        if (trailingPart.isNotEmpty()) {
            withStyle(SpanStyle(fontWeight = unitWeight, fontFeatureSettings = TABULAR_NUMBERS_FEATURE)) {
                append(trailingPart)
            }
        }
    }
}

fun styleWeightDelta(
    text: String,
    deltaWeight: FontWeight = FontWeight.Bold,
    labelWeight: FontWeight = FontWeight.Normal,
): AnnotatedString = buildAnnotatedString {
    var cursor = 0
    for (match in weightDeltaNumberRegex.findAll(text)) {
        if (match.range.first > cursor) {
            withStyle(SpanStyle(fontWeight = labelWeight, fontFeatureSettings = TABULAR_NUMBERS_FEATURE)) {
                append(text.substring(cursor, match.range.first))
            }
        }
        withStyle(SpanStyle(fontWeight = deltaWeight, fontFeatureSettings = TABULAR_NUMBERS_FEATURE)) {
            append(match.value)
        }
        cursor = match.range.last + 1
    }
    if (cursor < text.length) {
        withStyle(SpanStyle(fontWeight = labelWeight, fontFeatureSettings = TABULAR_NUMBERS_FEATURE)) {
            append(text.substring(cursor))
        }
    }
}

fun buildLabelValueText(
    label: String,
    value: String,
    labelWeight: FontWeight = FontWeight.Normal,
    valueWeight: FontWeight = FontWeight.SemiBold,
): AnnotatedString = buildAnnotatedString {
    withStyle(SpanStyle(fontWeight = labelWeight, fontFeatureSettings = TABULAR_NUMBERS_FEATURE)) {
        append(label)
    }
    withStyle(SpanStyle(fontWeight = valueWeight, fontFeatureSettings = TABULAR_NUMBERS_FEATURE)) {
        append(value)
    }
}
