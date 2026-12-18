package com.dayone.app.domain.formatter

import com.dayone.app.domain.model.BabyGender
import com.dayone.app.domain.model.BabyProfile

/**
 * Formats personalized Greek calendar titles and inflects Greek baby names into the genitive case.
 */
object BabyTitleFormatter {

    const val DEFAULT_TITLE = "Ημερολόγιο νεογνού"

    private val wordRegex = Regex("[^\\s-]+")

    /**
     * Builds the localized top-bar subtitle from [profile], falling back to [DEFAULT_TITLE] when
     * no name is configured.
     */
    fun formatCalendarTitle(profile: BabyProfile?): String =
        formatCalendarTitle(profile?.name.orEmpty(), profile?.gender)

    /**
     * Builds the localized calendar subtitle for [rawName] and optional [gender].
     *
     * Uses `"Ημερολόγιο του/της <γενική>"` when gender is known, or `"Ημερολόγιο • <όνομα>"` when
     * gender has not been selected.
     */
    fun formatCalendarTitle(rawName: String, gender: BabyGender?): String {
        val cleanName = normalizeWhitespace(rawName) ?: return DEFAULT_TITLE

        return when (gender) {
            BabyGender.BOY -> "Ημερολόγιο του ${inflectGreekNameToGenitive(cleanName, BabyGender.BOY)}"
            BabyGender.GIRL -> "Ημερολόγιο της ${inflectGreekNameToGenitive(cleanName, BabyGender.GIRL)}"
            null -> "Ημερολόγιο • $cleanName"
        }
    }

    /**
     * Inflects each whitespace- or hyphen-separated token of [rawName] into the Greek genitive case.
     *
     * When [gender] is `null`, feminine endings are tried first and masculine endings second so
     * personal summary titles still read naturally without a stored gender. Invariable Greek names
     * (e.g. `Ελισάβετ`) and non-Greek names are preserved unchanged.
     *
     * @param rawName Raw baby name input; extra whitespace is collapsed before inflection.
     * @param gender Optional baby gender to disambiguate declension rules.
     * @return The normalized name inflected in genitive case, or an empty string if [rawName] is blank.
     */
    fun inflectGreekNameToGenitive(rawName: String, gender: BabyGender? = null): String {
        val cleanName = normalizeWhitespace(rawName) ?: return ""

        return wordRegex.replace(cleanName) { matchResult ->
            inflectWordToken(matchResult.value, gender)
        }
    }

    private fun inflectWordToken(word: String, gender: BabyGender?): String {
        if (word.length < 2) return word

        val letters = word.filter { it.isLetter() }
        val isAllCaps = letters.isNotEmpty() && letters.all { it.isUpperCase() }
        val lower = word.lowercase(GREEK_LOCALE).let {
            if (it.endsWith('σ')) it.dropLast(1) + 'ς' else it
        }

        return when (gender) {
            BabyGender.BOY -> inflectBoyWordToken(word, lower, isAllCaps)
            BabyGender.GIRL -> inflectGirlWordToken(word, lower, isAllCaps)
            null -> {
                val girlInflected = inflectGirlWordToken(word, lower, isAllCaps)
                if (girlInflected != word) girlInflected else inflectBoyWordToken(word, lower, isAllCaps)
            }
        }
    }

    private fun inflectBoyWordToken(word: String, lower: String, isAllCaps: Boolean): String =
        when {
            lower.endsWith("ος") && word.length > 2 ->
                word.dropLast(2) + if (isAllCaps) "ΟΥ" else "ου"

            lower.endsWith("ός") && word.length > 2 ->
                word.dropLast(2) + if (isAllCaps) "ΟΎ" else "ού"

            lower.endsWith("ης") ||
                lower.endsWith("ής") ||
                lower.endsWith("ας") ||
                lower.endsWith("άς") ||
                lower.endsWith("ις") ||
                lower.endsWith("ίς") ||
                lower.endsWith("ες") ||
                lower.endsWith("ές") ||
                lower.endsWith("ους") ||
                lower.endsWith("ούς") -> word.dropLast(1)

            lower.endsWith("ων") && word.length >= 4 ->
                word + if (isAllCaps) "Α" else "α"

            else -> word
        }

    private fun inflectGirlWordToken(word: String, lower: String, isAllCaps: Boolean): String =
        when {
            lower.endsWith("α") ||
                lower.endsWith("ά") ||
                lower.endsWith("η") ||
                lower.endsWith("ή") ||
                lower.endsWith("ω") ||
                lower.endsWith("ώ") -> word + if (isAllCaps) "Σ" else "ς"

            else -> word
        }
}
