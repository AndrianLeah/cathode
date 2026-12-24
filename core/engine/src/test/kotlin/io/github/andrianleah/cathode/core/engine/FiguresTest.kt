package io.github.andrianleah.cathode.core.engine

import android.icu.text.SimpleDateFormat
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

    /** The service writes a day as the newest Android does; the one of the TV may use other dots and other spaces. */
    @Test
    fun `a day is found where the TV itself writes one a little differently`() {
        fun old(tag: String, pattern: String, september: String) = SimpleDateFormat(pattern, Locale.forLanguageTag(tag)).apply {
            dateFormatSymbols = dateFormatSymbols.apply { shortMonths = shortMonths.also { it[8] = september } }
        }
        listOf(
            Triple(old("pt-BR", "d 'de' MMM 'de' y", "set"), "Publicado em 30 de set. de 2010", "30 de set. de 2010"),
            Triple(old("ru", "d MMM y 'г'.", "сент."), "Дата публикации: 30 сент. 2010\u202Fг.", "30 сент. 2010\u202Fг."),
            Triple(old("uk", "d MMM y 'р'.", "вер."), "Опубліковано 30 вер. 2010\u202Fр.", "30 вер. 2010\u202Fр."),
            Triple(old("it", "dd MMM y", "set."), "Pubblicato il giorno 30 set 2010", "30 set 2010"),
        ).forEach { (format, text, day) -> assertEquals(Figure(text, day), dateIn(text, format)) }
    }

    /** What the service says of one video in a language, and the figure in each sentence. */
    private class Said(val tag: String, val short: Pair<String, String>, val whole: Pair<String, String>, val day: Pair<String, String>)

    /** As it answered on 2026-12-24. */
    private val said = listOf(
        Said("en", "23M views" to "23M", "23,718,111 views" to "23,718,111", "Published on Nov 10, 2014" to "Nov 10, 2014"),
        Said("it", "23\u00A0Mln di visualizzazioni" to "23\u00A0Mln", "23.718.111 visualizzazioni" to "23.718.111", "Pubblicato il giorno 10 nov 2014" to "10 nov 2014"),
        Said("es", "23\u00A0M de visualizaciones" to "23\u00A0M", "23.718.111 visualizaciones" to "23.718.111", "Publicado el 10 nov 2014" to "10 nov 2014"),
        Said("pt-BR", "23\u00A0mi de visualizações" to "23\u00A0mi", "23.718.111 visualizações" to "23.718.111", "Publicado em 10 de nov. de 2014" to "10 de nov. de 2014"),
        Said("fr", "23\u00A0M de vues" to "23\u00A0M", "23\u202F718\u202F111\u00A0vues" to "23\u202F718\u202F111", "Publiée le 10 nov. 2014" to "10 nov. 2014"),
        Said("de", "23\u00A0Mio. Aufrufe" to "23\u00A0Mio.", "23.718.111 Aufrufe" to "23.718.111", "Veröffentlicht am 10.11.2014" to "10.11.2014"),
        Said("nl", "23\u00A0mln. weergaven" to "23\u00A0mln.", "23.718.111 weergaven" to "23.718.111", "Gepubliceerd op 10 nov 2014" to "10 nov 2014"),
        Said("pl", "23\u00A0mln wyświetleń" to "23\u00A0mln", "23\u00A0718\u00A0111 wyświetleń" to "23\u00A0718\u00A0111", "Opublikowano 10 lis 2014" to "10 lis 2014"),
        Said("tr", "23\u00A0Mn görüntüleme" to "23\u00A0Mn", "23.718.111 görüntüleme" to "23.718.111", "10 Kas 2014 tarihinde yayınlandı" to "10 Kas 2014"),
        Said("ru", "23\u00A0млн просмотров" to "23\u00A0млн", "23\u00A0718\u00A0111 просмотров" to "23\u00A0718\u00A0111", "Дата публикации: 10 нояб. 2014\u202Fг." to "10 нояб. 2014\u202Fг."),
        Said("uk", "23\u00A0млн переглядів" to "23\u00A0млн", "23\u00A0718\u00A0111 переглядів" to "23\u00A0718\u00A0111", "Опубліковано 10 лист. 2014\u202Fр." to "10 лист. 2014\u202Fр."),
        Said("ja", "2371万回視聴" to "2371万", "23,718,111回視聴" to "23,718,111", "公開日: 2014/11/10" to "2014/11/10"),
        Said("ko", "조회수 2371만회" to "2371만", "조회수 23,718,111회" to "23,718,111", "게시 날짜: 2014. 11. 10." to "2014. 11. 10."),
        Said("zh-CN", "2371万次观看" to "2371万", "23,718,111次观看" to "23,718,111", "2014年11月10日发布" to "2014年11月10日"),
        Said("zh-TW", "觀看次數：2371萬次" to "2371萬", "觀看次數：23,718,111次" to "23,718,111", "發布日期：2014年11月10日" to "2014年11月10日"),
    )

    @Test
    fun `the figures are found in every language Cathode speaks`() = said.forEach { said ->
        val locale = Locale.forLanguageTag(said.tag)
        assertEquals(said.short.second, count(said.short.first, locale), said.tag)
        assertEquals(said.whole.second, count(said.whole.first, locale), said.tag)
        assertEquals(said.day.second, date(said.day.first, locale), said.tag)
    }

    @Test
    fun `what is no date shows as the service said it`() {
        assertEquals(Figure("Premieres in 2 hours", null), dateIn("Premieres in 2 hours", Locale.US))
        assertEquals(null, date("2 hours ago"))
        assertEquals(null, date("Nov 45, 2014"))
    }
}
