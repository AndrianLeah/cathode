package io.github.andrianleah.cathode.feature.search

/** The letters the keyboard has, in the order the globe goes round them: three rows of eleven. */
internal enum class Letters(val rows: List<String>) {
    Latin(listOf("qwertyuiop-", "asdfghjkl'&", "zxcvbnm.,!?")),
    Russian(listOf("йцукенгшщзх", "фывапролджэ", "ячсмитьбюъё")),
    Ukrainian(listOf("йцукенгшщзх", "фівапролджє", "ячсмитьбюїґ")),
    ;

    val next: Letters get() = entries[(ordinal + 1) % entries.size]

    companion object {
        /** The letters of a [language] (ISO 639). */
        fun of(language: String): Letters = when (language) {
            "ru" -> Russian
            "uk" -> Ukrainian
            else -> Latin
        }
    }
}

/** What the first three rows show: the letters, or others in their place. */
internal enum class Signs { Letters, Digits, Accents }

private val DIGITS = listOf("1234567890-", "@#$€%&+=/*_", "()\"':;.,!?~")

/** Those that Italian, Spanish, Portuguese, French, German, Dutch, Polish and Turkish use most. */
private val ACCENTS = listOf("àáâãäąçćèéê", "ëęğìíïłñńòó", "ôõöśşßùúüźż")

/** What a key does. */
internal sealed interface Does {
    data class Type(val sign: String) : Does
    data object Voice : Does
    data object NextLetters : Does
    data object AndroidKeyboard : Does
    data object Space : Does
    data object Accents : Does
    data object Digits : Does
    data object Erase : Does
}

/** A key, and the [columns] of the eleven it takes: only the space bar takes several. */
internal class KeyPlace(val does: Does, val columns: IntRange)

internal const val COLUMNS = 11

/** Three lines of letters, and the one with the space bar. */
internal const val LINES = 4

/** The keyboard's four rows. Without [voice] the TV has nothing to hear you with. */
internal fun keys(letters: Letters, signs: Signs, voice: Boolean): List<List<KeyPlace>> {
    val rows = when (signs) {
        Signs.Letters -> letters.rows
        Signs.Digits -> DIGITS
        Signs.Accents -> ACCENTS
    }
    return rows.map { row -> row.mapIndexed { column, sign -> KeyPlace(Does.Type(sign.toString()), column..column) } } +
        listOf(lastRow(letters, voice))
}

private fun lastRow(letters: Letters, voice: Boolean): List<KeyPlace> {
    val before = listOfNotNull(Does.Voice.takeIf { voice }, Does.NextLetters, Does.AndroidKeyboard)
    val after = listOfNotNull(Does.Accents.takeIf { letters == Letters.Latin }, Does.Digits, Does.Erase)
    val space = before.size until COLUMNS - after.size
    return before.mapIndexed { column, does -> KeyPlace(does, column..column) } +
        KeyPlace(Does.Space, space) +
        after.mapIndexed { index, does -> (space.last + 1 + index).let { KeyPlace(does, it..it) } }
}
