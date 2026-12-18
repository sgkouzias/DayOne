package com.dayone.app.domain.formatter

import com.dayone.app.domain.model.WeightDeltaSummary

/**
 * Formats actual weight before/after deltas in Greek with explicit signs (`+g` / `-g`).
 */
object WeightDeltaFormatter {
    /** Formats [deltaGrams] with an explicit leading `+` or `-` sign (or `0 g`). */
    fun formatSignedGrams(deltaGrams: Int): String = when {
        deltaGrams > 0 -> String.format(GREEK_LOCALE, "+%,d g", deltaGrams)
        deltaGrams < 0 -> String.format(GREEK_LOCALE, "-%,d g", -deltaGrams)
        else -> "0 g"
    }

    /** Formats previous-measurement and birth-weight deltas into a single compact Greek label. */
    fun formatCompact(delta: WeightDeltaSummary): String {
        val deltaPrev = delta.deltaFromPreviousGrams
        val deltaBirth = delta.deltaFromBirthGrams

        return when {
            delta.isPreviousSameAsBirth && deltaBirth != null ->
                "${formatSignedGrams(deltaBirth)} από γέννηση"

            deltaPrev != null && deltaBirth != null -> {
                val prevRef = delta.previousActualDate?.let { " από ${it.format(DAY_MONTH_SHORT_FORMATTER)}" } ?: " από προηγ."
                "${formatSignedGrams(deltaPrev)}$prevRef • ${formatSignedGrams(deltaBirth)} από γέννηση"
            }

            deltaPrev != null -> {
                val prevRef = delta.previousActualDate?.let { " από ${it.format(DAY_MONTH_SHORT_FORMATTER)}" } ?: " από προηγ."
                "${formatSignedGrams(deltaPrev)}$prevRef"
            }

            deltaBirth != null ->
                "${formatSignedGrams(deltaBirth)} από γέννηση"

            else -> ""
        }
    }
}
