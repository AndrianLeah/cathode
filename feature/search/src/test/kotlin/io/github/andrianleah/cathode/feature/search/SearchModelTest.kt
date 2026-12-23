package io.github.andrianleah.cathode.feature.search

import androidx.lifecycle.SavedStateHandle
import io.github.andrianleah.cathode.core.feed.FeedLoader
import io.github.andrianleah.cathode.core.feed.FeedState
import io.github.andrianleah.cathode.core.model.Card
import io.github.andrianleah.cathode.core.model.CardPage
import io.github.andrianleah.cathode.core.model.CardRow
import io.github.andrianleah.cathode.core.model.NextPage
import io.github.andrianleah.cathode.core.testing.FakeConnection
import io.github.andrianleah.cathode.core.testing.FakeSearch
import io.github.andrianleah.cathode.core.testing.Samples
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class SearchModelTest {
    private val connection = FakeConnection()
    private val saved = SavedStateHandle()

    /** The words whose suggestions were asked for. */
    private val wished = mutableListOf<String>()
    private val search = FakeSearch().apply {
        suggested = { words -> listOf("$words one", "$words two").also { wished += words } }
        found = { words -> flowOf(listOf(row(words))) }
    }

    @Before fun byTheClock() = Dispatchers.setMain(StandardTestDispatcher())

    @After fun asBefore() = Dispatchers.resetMain()

    /** One card, named as the words it was found with. */
    private fun row(words: String, next: NextPage<Card>? = null) = CardRow(title = "", listOf<Card>(card(words)), next)

    private fun card(title: String) = Samples.home.first().cards.first().copy(id = title, title = title)

    private fun TestScope.model() = SearchModel(search, connection, saved).also { runCurrent() }

    private fun TestScope.after(ms: Long) {
        advanceTimeBy(ms)
        runCurrent()
    }

    private fun SearchModel.typeAll(letters: String) = letters.forEach { type(it.toString()) }

    private fun FeedLoader<Card>.titles() = (state.value as FeedState.Rows<Card>).rows.first().cards.map { it.title }

    /** What the results on the page were found with, and what they are. */
    private fun SearchModel.shown() = found.value?.run { words to feed.titles() }

    private fun SearchModel.offered() = suggestions.value.map { it.text }

    @Test
    fun `suggestions come 150 ms after the last key, results 500 ms after it, asked quietly`() = runTest {
        val model = model()
        model.typeAll("cab")
        after(149)
        assertEquals(emptyList(), wished)
        after(1)
        assertEquals(listOf("cab"), wished)
        assertEquals(listOf("cab one", "cab two"), model.offered())

        after(349)
        assertEquals(emptyList(), search.asked)
        after(1)
        assertEquals(listOf("cab" to true), search.asked)
        assertEquals("cab" to listOf("cab"), model.shown())
        assertEquals(emptyList(), search.kept)
    }

    @Test
    fun `ten letters in a row, or a held backspace, ask once each, at their end`() = runTest {
        val model = model()
        repeat(10) {
            model.type("a")
            after(100)
        }
        after(500)
        repeat(8) {
            model.erase()
            after(100)
        }
        after(500)
        assertEquals(listOf("a".repeat(10), "aa"), wished)
        assertEquals(listOf("a".repeat(10) to true, "aa" to true), search.asked)
    }

    @Test
    fun `what older words bring late is dropped`() = runTest {
        search.suggested = { words -> delay(1_000); listOf("$words one") }
        search.found = { words -> flow { delay(1_000); emit(listOf(row(words))) } }
        val model = model()
        model.type("c")
        after(600) // Both are asked for, and on their way.
        model.type("a")
        after(1_100)
        assertEquals(emptyList(), model.offered())
        assertNull(model.shown())
        after(500)
        assertEquals(listOf("ca one"), model.offered())
        assertEquals("ca" to listOf("ca"), model.shown())
    }

    @Test
    fun `results stay, and grow, until newer ones have a row`() = runTest {
        val more = NextPage { CardPage(listOf<Card>(card("more")), next = null) }
        search.found = { words -> flow { if (words != "c") delay(1_000); emit(listOf(row(words, more))) } }
        val model = model()
        model.type("c")
        after(500)
        model.type("a")
        after(800)
        model.found.value!!.feed.loadMore(0)
        after(0)
        assertEquals("c" to listOf("c", "more"), model.shown())
        after(700)
        assertEquals("ca" to listOf("ca"), model.shown())
    }

    @Test
    fun `nothing found, an error or no network leave the page as it is`() = runTest {
        val model = model()
        model.type("c")
        after(500)

        search.found = { flowOf(emptyList()) }
        model.type("a")
        after(1_000)
        assertEquals("c" to listOf("c"), model.shown())

        search.found = { flow { throw IOException("A search failed") } }
        search.suggested = { throw IOException("A search failed") }
        model.type("b")
        after(1_000)
        assertEquals("c" to listOf("c"), model.shown())

        connection.online.value = false
        model.type("i")
        after(1_000)
        assertEquals("c" to listOf("c"), model.shown())

        search.found = { words -> flowOf(listOf(row(words))) }
        connection.online.value = true
        after(0)
        assertEquals("cabi" to listOf("cabi"), model.shown())
    }

    @Test
    fun `suggestions that did not come leave those that still go on from the words`() = runTest {
        search.kept += listOf("cabin by hand", "sourdough")
        search.suggested = { listOf("cabbage", "cable") }
        val model = model()
        model.typeAll("cab")
        after(200)
        assertEquals(listOf("cabin by hand", "cabbage", "cable"), model.offered())

        search.suggested = { throw IOException("A search failed") }
        model.type("l")
        after(200)
        assertEquals(listOf("cable"), model.offered())
    }

    @Test
    fun `with nothing typed there are the past searches at once, and no results`() = runTest {
        search.kept += listOf("cabin by hand", "rain on a window")
        val model = model()
        val past = listOf(Suggestion("cabin by hand", past = true), Suggestion("rain on a window", past = true))
        assertEquals(past, model.suggestions.value)

        model.type("x")
        after(1_000)
        model.erase()
        after(0)
        assertEquals(past, model.suggestions.value)
        assertNull(model.found.value)
    }

    @Test
    fun `spaces alone search for nothing, and one more changes nothing`() = runTest {
        val model = model()
        model.typeAll("  ")
        after(1_000)
        assertEquals(emptyList(), wished)
        assertEquals(emptyList(), search.asked)

        model.typeAll("cab")
        after(1_000)
        model.type(" ")
        after(1_000)
        assertEquals("  cab ", model.words.value)
        assertEquals(listOf("cab" to true), search.asked)
        assertEquals("cab" to listOf("cab"), model.shown())
    }

    @Test
    fun `the words of the results typed again ask for nothing`() = runTest {
        val model = model()
        model.typeAll("cab")
        after(1_000)
        model.type("i")
        after(100)
        model.erase()
        after(1_000)
        assertEquals(listOf("cab" to true), search.asked)
    }

    @Test
    fun `backspace takes one letter, however many signs that is`() = runTest {
        val model = model()
        model.typeAll("aè")
        model.type("e\u0301") // An accent apart, as some keyboards send it.
        model.type("👩‍👩‍👧")
        model.type("🇮🇹")
        val left = List(6) { model.erase(); model.words.value }
        assertEquals(listOf("aèe\u0301👩‍👩‍👧", "aèe\u0301", "aè", "a", "", ""), left)
    }

    @Test
    fun `past 200 letters nothing more is typed`() = runTest {
        val model = model()
        model.type("a".repeat(199))
        model.type("👩‍👩‍👧")
        assertEquals(199, model.words.value.length)
        model.type("b")
        model.type("c")
        assertEquals("a".repeat(199) + "b", model.words.value)
    }

    @Test
    fun `a past search is gone as soon as it is taken off`() = runTest {
        search.kept += listOf("cabin by hand", "rain on a window")
        val model = model()
        model.forget(model.suggestions.value.first())
        after(0)
        assertEquals(listOf("rain on a window"), model.offered())
        assertEquals(listOf("rain on a window"), search.kept)
    }

    @Test
    fun `the words are there again after Android stopped the app, with what goes with them`() = runTest {
        saved["words"] = "cab"
        val model = model()
        assertEquals("cab", model.words.value)
        after(500)
        assertEquals(listOf("cab one", "cab two"), model.offered())
        assertEquals("cab" to listOf("cab"), model.shown())
    }

    @Test
    fun `a search you mean is made at once, with your account, and is on the page before it has found anything`() = runTest {
        search.found = { words -> flow { delay(1_000); emit(listOf(row(words))) } }
        val model = model()
        model.typeAll("cab")
        model.choose("cable car")
        after(0)
        assertEquals("cable car", model.words.value)
        assertEquals(Stage.Results, model.stage.value)
        assertEquals(listOf("cable car" to false), search.asked)
        assertEquals(FeedState.Loading, model.found.value?.feed?.state?.value)

        after(1_000)
        assertEquals("cable car" to listOf("cable car"), model.shown())
    }

    @Test
    fun `it ends the one that was on its way for the letters typed before`() = runTest {
        search.found = { words -> flow { delay(1_000); emit(listOf(row(words))) } }
        val model = model()
        model.typeAll("cab")
        after(600)
        model.choose("cab") // The same words: only that it is meant is new.
        after(3_000)
        assertEquals(listOf("cab" to true, "cab" to false), search.asked)
        assertEquals("cab" to listOf("cab"), model.shown())
    }

    @Test
    fun `going down to the results of what you typed keeps them, and the words among the past searches`() = runTest {
        val model = model()
        model.typeAll("cab ")
        after(500)
        val typed = model.found.value
        model.toResults()
        after(1_000)
        assertEquals(Stage.Results, model.stage.value)
        assertSame(typed, model.found.value)
        assertEquals(listOf("cab" to true), search.asked)
        assertEquals(listOf("cab"), search.kept)
    }

    @Test
    fun `going down before they are there searches for what you typed`() = runTest {
        val model = model()
        model.typeAll("cab")
        after(500)
        model.type("i")
        model.toResults()
        after(1_000)
        assertEquals(Stage.Results, model.stage.value)
        assertEquals(listOf("cab" to true, "cabi" to false), search.asked)
        assertEquals("cabi" to listOf("cabi"), model.shown())
    }

    @Test
    fun `with nothing typed there is nowhere to go down to`() = runTest {
        val model = model()
        model.typeAll("  ")
        model.toResults()
        after(1_000)
        assertEquals(Stage.Typing, model.stage.value)
        assertEquals(emptyList(), search.asked)
    }

    @Test
    fun `back at the keyboard the words and what they found are still there, and the search is a past one`() = runTest {
        val model = model()
        model.choose("cabin by hand")
        after(1_000)
        model.toKeyboard()
        after(1_000)
        assertEquals(Stage.Typing, model.stage.value)
        assertEquals("cabin by hand", model.words.value)
        assertEquals("cabin by hand" to listOf("cabin by hand"), model.shown())
        assertEquals(listOf("cabin by hand" to false), search.asked)

        repeat(13) { model.erase() }
        after(0)
        assertEquals(listOf(Suggestion("cabin by hand", past = true)), model.suggestions.value)
    }

    @Test
    fun `results you were at are asked for again after Android stopped the app, at once and quietly`() = runTest {
        model().choose("cabin by hand")
        after(1_000)
        search.asked.clear()

        val again = model()
        assertEquals(Stage.Results, again.stage.value)
        assertEquals("cabin by hand", again.words.value)
        assertEquals(listOf("cabin by hand" to true), search.asked)
        assertEquals("cabin by hand" to listOf("cabin by hand"), again.shown())
    }
}
