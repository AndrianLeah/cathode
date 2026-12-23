package io.github.andrianleah.cathode.core.engine

import io.github.andrianleah.cathode.core.model.Figure
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class FiguresTest {
    private fun count(text: String, locale: Locale = Locale.US) = countIn(text, locale).value

    private fun date(text: String, locale: Locale = Locale.US) = dateIn(text, locale).value

    @Test
    fun `a count is found with the short word that belongs to it`() {
        assertEquals("23M", count("23M views"))
        assertEquals("636", count("636 watching"))
        assertEquals("1,204", count("1,204 views"))
        assertEquals("1.1K", count("1.1K watching now"))
    }

    @Test
    fun `a count is read by the rules of the language`() {
        assertEquals("452 Mln", count("452 Mln di visualizzazioni", Locale.ITALY))
        assertEquals("4.5億", count("4.5億 回視聴", Locale.JAPAN))
        assertEquals("1.2만", count("조회수 1.2만회", Locale.KOREA))
        assertEquals("1,2 Mio.", count("1,2 Mio. Aufrufe", Locale.GERMANY))
        assertEquals("1\u202F204", count("1\u202F204 vues", Locale.FRANCE))
    }

    @Test
    fun `the first letter of the next word is no part of a count`() {
        assertEquals("12", count("12 Minuten", Locale.GERMANY))
        assertEquals("3", count("3 Million-dollar views"))
    }

    @Test
    fun `without a number there is no count, only the sentence`() {
        assertEquals(Figure("No views", null), countIn("No views", Locale.US))
    }

    @Test
    fun `a date is found where it stands in the sentence`() {
        assertEquals("Nov 10, 2014", date("Published on Nov 10, 2014"))
        assertEquals("Jan 13, 2026", date("Started streaming on Jan 13, 2026"))
        assertEquals("10 nov 2014", date("Pubblicato il 10 nov 2014", Locale.ITALY))
        assertEquals("Nov 10, 2014", date("Nov 10, 2014"))
    }

    @Test
    fun `what is no date shows as the service said it`() {
        assertEquals(Figure("Premieres in 2 hours", null), dateIn("Premieres in 2 hours", Locale.US))
        assertEquals(null, date("2 hours ago"))
        assertEquals(null, date("Nov 45, 2014"))
    }
}
