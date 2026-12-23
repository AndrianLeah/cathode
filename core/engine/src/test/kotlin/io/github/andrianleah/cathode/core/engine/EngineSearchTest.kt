package io.github.andrianleah.cathode.core.engine

import com.liskovsoft.mediaserviceinterfaces.ContentService
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import io.github.andrianleah.cathode.core.model.Card
import io.github.andrianleah.cathode.core.model.CardRow
import io.github.andrianleah.cathode.core.model.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class EngineSearchTest {
    private val session = FakeSession()

    /** What the search has been asked, in turn. */
    private val asked = mutableListOf<String>()
    private var found: () -> List<MediaGroup>? = { emptyList() }
    private var suggested: () -> List<String>? = { emptyList() }
    private val more = mutableMapOf<MediaGroup, MediaGroup>()

    private val door = object : SearchDoor {
        override fun results(words: String, asYou: Boolean) = found().also { asked += "$words${if (asYou) " as you" else ""}" }
        override fun more(group: MediaGroup, asYou: Boolean) = more[group].also { asked += "more${if (asYou) " as you" else ""}" }
        override fun suggestions(words: String) = suggested().also { asked += "suggestions $words" }
        override fun past() = listOf("sourdough", "northern lights live")
        override fun keep(words: String) { asked += "keep $words" }
        override fun forget(words: String) { asked += "forget $words" }
    }
    private val search = EngineSearch(Asking({ fake<ContentService>() }, session), door)

    @Before
    fun clearLog() = ShadowLog.clear()

    private suspend fun results(words: String = "cab", quiet: Boolean = true): List<CardRow<Card>> = search.results(words, quiet).first()
    private fun List<CardRow<Card>>.ids() = map { row -> row.title to row.cards.map { it.id } }
    private fun video(id: String) = foundItem("Video $id", "Slow Timber • 1K views", videoId = id)
    private fun short(id: String) = foundItem("Short $id", "Slow Timber • 1K views", videoId = id, shorts = true)

    @Test
    fun `videos, channels and playlists stay as they were found, and the first row has no title`() = runTest {
        found = {
            listOf(
                group("Search results for cab", video("a"), foundItem("Slow Timber", "@slow", channel = "UCslow"), short("s"), foundItem("Weeks", "Slow Timber", channel = "VLPLweeks")),
                group("Shorts", short("s")),
                group("People also watched", video("b")),
            )
        }

        val rows = results()

        assertEquals(listOf("" to listOf("a", "UCslow", "VLPLweeks"), "People also watched" to listOf("b")), rows.ids())
        assertEquals(Channel("UCslow", "Slow Timber", "", "picture"), rows[0].cards[1])
    }

    @Test
    fun `a first row that begins with Shorts alone is read on, and no further than three pages`() = runTest {
        val pages = List(4) { page -> group(null, short("$page"), nextPage = "$page") }
        pages.zipWithNext().forEach { (page, next) -> more[page] = next }
        found = { listOf(pages[0], group("Others", video("b"))) }
        assertEquals(listOf("Others" to listOf("b")), results().ids())
        assertEquals(listOf("cab", "more", "more"), asked)

        more[pages[1]] = group(null, video("a"))
        assertEquals(listOf("" to listOf("a"), "Others" to listOf("b")), results().ids())
    }

    @Test
    fun `typing is asked without the account, and so is what comes after`() = runTest {
        found = { listOf(group("Results", video("a"), nextPage = "1").also { more[it] = group("Results", video("b")) }) }

        val next = assertNotNull(results(quiet = true).single().next).load()

        assertEquals(listOf("b"), next.cards.map { it.id })
        assertEquals(listOf("cab", "more"), asked)
    }

    @Test
    fun `a search you mean is asked with the account, once, and kept`() = runTest {
        found = { listOf(group("Results", video("a"), nextPage = "1").also { more[it] = group("Results", video("b")) }) }

        assertNotNull(results(quiet = false).single().next).load()

        assertEquals(listOf("keep cab", "cab as you", "more as you"), asked)
    }

    @Test
    fun `nothing found is one empty page`() = runTest {
        assertEquals(listOf(emptyList()), search.results("cab", quiet = true).toList())
        assertEquals(listOf(emptyList()), search.results("cab", quiet = false).toList())
    }

    @Test
    fun `no answer is an error, not an empty page`() = runTest {
        found = { null }

        assertFailsWith<IOException> { results(quiet = true) }
        assertFailsWith<IOException> { results(quiet = false) }
    }

    @Test
    fun `a sign-in the service refuses does not keep a search from what anybody finds`() = runTest {
        val refused = IllegalStateException("AuthError: invalid_grant")
        session.refused = refused
        val answers = mutableListOf<() -> List<MediaGroup>?>({ throw refused }, { listOf(group("Results", video("a"))) })
        found = { answers.removeAt(0)() }

        assertEquals(listOf("" to listOf("a")), results(quiet = false).ids())
    }

    @Test
    fun `what is answered as to nobody is an error only where the account was asked for`() = runTest {
        session.overlooked = true
        found = { listOf(group("Results", video("a"))) }

        assertFailsWith<IOException> { results(quiet = false) }
        assertEquals(1, results(quiet = true).size)
    }

    @Test
    fun `suggestions are the service's own, and none is none`() = runTest {
        suggested = { listOf("cabin", "cabin build") }
        assertEquals(listOf("cabin", "cabin build"), search.suggestions("cab"))

        suggested = { null }
        assertEquals(emptyList(), search.suggestions("cab"))
    }

    @Test
    fun `the words are sent without what would break the request`() = runTest {
        results("  a\\b\n\tc\u0000  ")
        search.suggestions(" cab\\")
        search.keep("cab\n")
        search.forget("cab")

        assertEquals(listOf("a b c", "suggestions cab", "keep cab", "forget cab"), asked)
    }

    @Test
    fun `quotes, signs and an emoji go as they are`() = runTest {
        results("l'acqua \"che balla\" & 50% #1 🏔")

        assertEquals(listOf("l'acqua \"che balla\" & 50% #1 🏔"), asked)
    }

    @Test
    fun `without a single letter nothing is asked`() = runTest {
        for (words in listOf("", "   ", "\\", "\n")) {
            assertEquals(emptyList(), results(words, quiet = true))
            assertEquals(emptyList(), results(words, quiet = false))
            assertEquals(emptyList(), search.suggestions(words))
            search.keep(words)
        }

        assertEquals(emptyList(), asked)
    }

    @Test
    fun `what fails says how, never what was searched for`() = runTest {
        found = { throw IllegalStateException("cab", IOException("cab")) }
        suggested = found.let { { throw IllegalStateException("cab") } }

        val errors = listOf(
            assertFailsWith<IOException> { results(quiet = true) }, assertFailsWith<IOException> { results(quiet = false) },
            assertFailsWith<IOException> { search.suggestions("cab") },
        )

        errors.forEach { assertNull(it.cause); assertTrue("cab" !in it.message.orEmpty()) }
        val log = ShadowLog.getLogs().filter { it.tag.startsWith("Cathode") }
        assertTrue(log.any { "IllegalStateException" in it.msg && "IOException" in it.msg }, "$log")
        assertTrue(log.none { "cab" in it.msg || it.throwable != null }, "$log")
    }

    @Test
    fun `the past searches come as they were made, the last one first`() = runTest {
        assertEquals(listOf("sourdough", "northern lights live"), search.past())
    }

    @Test
    fun `a sign-in that cannot be renewed keeps nothing back that needs no account`() = runTest {
        session.notRenewed = IllegalStateException(IOException("no network"))
        suggested = { listOf("cable car") }
        found = { listOf(group("Results", video("a"))) }

        assertEquals(listOf("sourdough", "northern lights live"), search.past())
        search.keep("cab")
        search.forget("sourdough")
        assertEquals(listOf("cable car"), search.suggestions("cab"))
        assertEquals(listOf("" to listOf("a")), results(quiet = true).ids())
        assertEquals(listOf("keep cab", "forget sourdough", "suggestions cab", "cab"), asked)
        assertFailsWith<IOException> { results(quiet = false) }
    }
}
