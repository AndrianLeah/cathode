package io.github.andrianleah.cathode.core.report

import org.json.JSONArray
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The link that carries a report, against the examples that the page of the site is tested with too. */
@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class)
class ReportLinksTest {
    private val links = ReportLinks(File("../../site/assets/report/words-1.txt").readBytes())
    private val String.digits get() = substringAfter('#')

    @Test
    fun `each example comes back whole, from the link it has and from a new one`() {
        val examples = JSONArray(File("../../site/tests/reports.json").readText())
        assertTrue(examples.length() >= 5)
        for (i in 0 until examples.length()) {
            val example = examples.getJSONObject(i)
            val report = example.getJSONArray("report").run { List(length(), ::getString) }.joinToString("\n")
            val made = links.of(report)
            assertEquals(report, links.textIn(made))
            assertEquals(report, links.textIn(example.getString("link")), "${example.getString("name")} is now $made")
        }
    }

    @Test
    fun `it goes to the page of the site, all digits after the mark`() {
        val link = links.of(FACTS, trace = null)
        assertEquals("https://andrianleah.github.io/cathode/report/", link.substringBefore('#'))
        assertTrue(link.digits.isNotEmpty() && link.digits.all { it in '0'..'9' }, link)
    }

    /** Lines that share nothing: the words can't help. */
    private fun strange(count: Int): Trace {
        val random = Random(1)
        fun word() = String(CharArray(12) { 'a' + random.nextInt(26) })
        return Trace(listOf("java.lang.Error") + List(count) { "at ${word()}.${word()}.${word()}:${random.nextInt(9999)}" })
    }

    @Test
    fun `one too long for a code loses lines from its middle`() {
        val trace = strange(200)
        val link = links.of(FACTS, trace)
        assertTrue(link.digits.length in 1_500..1_609, "${link.digits.length}")
        val report = links.textIn(link)!!.lines()
        assertEquals(trace.lines.take(8), report.drop(6).take(8))
        assertEquals(trace.lines.last(), report.last())
        val gone = report.single { it.startsWith("…") }.filter(Char::isDigit).toInt()
        assertEquals(trace.lines.size, report.size - 6 - 1 + gone)
    }

    @Test
    fun `one that repeats itself has no more lines than the page shows`() {
        val deep = Trace(listOf("java.lang.StackOverflowError") + List(1_024) { "at com.example.Card.draw:12" })
        val link = links.of(FACTS, deep)
        assertTrue(link.digits.length <= 1_609)
        assertContains(links.textIn(link)!!, "\n… 825 more lines\n")
    }

    @Test
    fun `what is no link of ours is none`() {
        val link = links.of(FACTS, trace = null)
        for (other in listOf("", link.substringBefore('#'), link.dropLast(9), "$link.", link.substringBefore('#') + "#12345", link.replace("#", "#9"))) {
            assertNull(links.textIn(other), other)
        }
    }
}
