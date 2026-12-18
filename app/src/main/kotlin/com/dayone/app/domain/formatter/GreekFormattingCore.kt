package com.dayone.app.domain.formatter

import java.text.Normalizer
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

val GREEK_LOCALE: Locale = Locale.forLanguageTag("el-GR")
val DATE_NUMERIC_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
val DAY_MONTH_SHORT_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM")
private val WHITESPACE_REGEX = Regex("\\s+")
private val GREEK_COMBINING_TONOS_REGEX =
    Regex("([\\u0370-\\u03FF\\u1F00-\\u1FFF]\\u0308?)[\\u0301\\u0341]")

fun formatTimeMinutes(minutesOfDay: Int): String {
    val clamped = minutesOfDay.coerceIn(0, 1439)
    return String.format(Locale.US, "%02d:%02d", clamped / 60, clamped % 60)
}

fun formatWeightGramsAndKg(grams: Float): String {
    val roundedGrams = grams.roundToInt()
    val kg = grams / 1000f
    return String.format(GREEK_LOCALE, "%,d g (%.2f kg)", roundedGrams, kg)
}

fun formatWeightGramsCompact(grams: Float): String =
    String.format(GREEK_LOCALE, "%,d g", grams.roundToInt())

fun normalizeWhitespace(raw: String?): String? =
    raw?.trim()?.replace(WHITESPACE_REGEX, " ")?.takeIf { it.isNotEmpty() }

fun String.toGreekUppercase(): String {
    val upper = uppercase(GREEK_LOCALE)
    val decomposed = Normalizer.normalize(upper, Normalizer.Form.NFD)
    val withoutGreekTonos = GREEK_COMBINING_TONOS_REGEX.replace(decomposed, "$1")
    return Normalizer.normalize(withoutGreekTonos, Normalizer.Form.NFC)
}
