package io.github.andrianleah.cathode.feature.search

import org.junit.Test
import kotlin.test.assertEquals

/** The keys of drawings 5 and 7 and of drafts 3 and 4. */
class LayoutsTest {
    private fun signs(letters: Letters, signs: Signs = Signs.Letters) =
        keys(letters, signs, voice = true).take(3).map { row -> row.joinToString("") { (it.does as Does.Type).sign } }

    @Test
    fun `the letters of each`() {
        assertEquals(listOf("qwertyuiop-", "asdfghjkl'&", "zxcvbnm.,!?"), signs(Letters.Latin))
        assertEquals(listOf("йцукенгшщзх", "фывапролджэ", "ячсмитьбюъё"), signs(Letters.Russian))
        assertEquals(listOf("йцукенгшщзх", "фівапролджє", "ячсмитьбюїґ"), signs(Letters.Ukrainian))
    }

    @Test
    fun `digits and signs, and accents, in place of the letters`() {
        assertEquals(listOf("1234567890-", "@#$€%&+=/*_", "()\"':;.,!?~"), signs(Letters.Russian, Signs.Digits))
        assertEquals(listOf("àáâãäąçćèéê", "ëęğìíïłñńòó", "ôõöśşßùúüźż"), signs(Letters.Latin, Signs.Accents))
    }

    @Test
    fun `every key has a column of its own, and there are none twice`() {
        for (letters in Letters.entries) for (signs in Signs.entries) for (voice in listOf(true, false)) {
            val rows = keys(letters, signs, voice)
            assertEquals(4, rows.size)
            rows.forEach { row -> assertEquals((0..10).toList(), row.flatMap { it.columns }) }
            val typed = rows.take(3).flatten().map { it.does }
            assertEquals(33, typed.toSet().size)
        }
    }

    private fun last(letters: Letters, voice: Boolean = true) = keys(letters, Signs.Letters, voice).last().map { it.does to it.columns.count() }

    @Test
    fun `the last line, where the space bar takes the room that is left`() {
        assertEquals(
            listOf(
                Does.Voice to 1, Does.NextLetters to 1, Does.AndroidKeyboard to 1, Does.Space to 5,
                Does.Accents to 1, Does.Digits to 1, Does.Erase to 1,
            ),
            last(Letters.Latin),
        )
        assertEquals(
            listOf(Does.Voice to 1, Does.NextLetters to 1, Does.AndroidKeyboard to 1, Does.Space to 6, Does.Digits to 1, Does.Erase to 1),
            last(Letters.Russian),
        )
        assertEquals(Does.Space to 6, last(Letters.Latin, voice = false)[2])
        assertEquals(Does.Space to 7, last(Letters.Ukrainian, voice = false)[2])
    }

    @Test
    fun `it opens on the letters of the TV's language, and goes round the three`() {
        assertEquals(Letters.Russian, Letters.of("ru"))
        assertEquals(Letters.Ukrainian, Letters.of("uk"))
        listOf("en", "it", "ja", "el", "").forEach { assertEquals(Letters.Latin, Letters.of(it), it) }
        assertEquals(Letters.entries.drop(1) + Letters.Latin, Letters.entries.map { it.next })
    }
}
