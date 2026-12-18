package com.dayone.app.domain.formatter

import java.text.Normalizer
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/** Greek locale (`el-GR`) used for uppercase conversions and number formatting. */
val GREEK_LOCALE: Locale = Locale.forLanguageTag("el-GR")

/** Shared immutable numeric date formatter (`dd/MM/yyyy`). */
val DATE_NUMERIC_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")

/** Shared immutable short day/month formatter (`dd/MM`). */
val DAY_MONTH_SHORT_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM")
private val WHITESPACE_REGEX = Regex("\\s+")
private val GREEK_COMBINING_TONOS_REGEX =
    Regex("([\\u0370-\\u03FF\\u1F00-\\u1FFF]\\u0308?)[\\u0301\\u0341]")

/** Formats [minutesOfDay] clamped to `0..1439` as 24-hour `HH:mm`. */
fun formatTimeMinutes(minutesOfDay: Int): String {
    val clamped = minutesOfDay.coerceIn(0, 1439)
    return String.format(Locale.US, "%02d:%02d", clamped / 60, clamped % 60)
}

/** Formats [grams] as Greek-localized grams and kilograms (e.g. `3.450 g (3,45 kg)`). */
fun formatWeightGramsAndKg(grams: Float): String {
    val roundedGrams = grams.roundToInt()
    val kg = grams / 1000f
    return String.format(GREEK_LOCALE, "%,d g (%.2f kg)", roundedGrams, kg)
}

/** Formats [grams] as rounded Greek-localized grams (e.g. `3.450 g`). */
fun formatWeightGramsCompact(grams: Float): String =
    String.format(GREEK_LOCALE, "%,d g", grams.roundToInt())

/** Collapses runs of whitespace in [raw] and returns `null` when the result is empty. */
fun normalizeWhitespace(raw: String?): String? =
    raw?.trim()?.replace(WHITESPACE_REGEX, " ")?.takeIf { it.isNotEmpty() }

/**
 * Converts this string to Greek uppercase (`el-GR`) and strips combining tonos marks while
 * preserving dialytika (e.g. `Μαΐας` -> `ΜΑΪΑΣ`).
 */
fun String.toGreekUppercase(): String {
    val upper = uppercase(GREEK_LOCALE)
    val decomposed = Normalizer.normalize(upper, Normalizer.Form.NFD)
    val withoutGreekTonos = GREEK_COMBINING_TONOS_REGEX.replace(decomposed, "$1")
    return Normalizer.normalize(withoutGreekTonos, Normalizer.Form.NFC)
}
