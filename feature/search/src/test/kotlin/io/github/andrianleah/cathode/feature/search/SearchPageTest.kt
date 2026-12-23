package io.github.andrianleah.cathode.feature.search

import android.os.Looper
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.model.Card
import io.github.andrianleah.cathode.core.model.CardRow
import io.github.andrianleah.cathode.core.model.Channel
import io.github.andrianleah.cathode.core.navigation.ChannelRoute
import io.github.andrianleah.cathode.core.navigation.SearchKey
import io.github.andrianleah.cathode.core.navigation.SearchRoute
import io.github.andrianleah.cathode.core.navigation.open
import io.github.andrianleah.cathode.core.navigation.page
import io.github.andrianleah.cathode.core.testing.FakeConnection
import io.github.andrianleah.cathode.core.testing.FakeSearch
import io.github.andrianleah.cathode.core.testing.SearchSamples
import io.github.andrianleah.cathode.core.testing.TvRule
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The page of Search as you type, at its results, and on the way from one to the other. */
@RunWith(RobolectricTestRunner::class)
class SearchPageTest {
    @get:Rule val tv = TvRule()

    private val connection = FakeConnection()
    private val search = FakeSearch(past = listOf("cabin by hand", "sourdough")).apply { found = { flowOf(SearchSamples.cabins) } }
    private val opened = mutableListOf<Card>()
    private lateinit var model: SearchModel
    private lateinit var navController: NavHostController

    private fun show() {
        model = SearchModel(search, connection, SavedStateHandle())
        tv.show { CathodeTheme { SearchPage(model, FakeEar(isThere = false), SearchKey(), onOpen = { opened += it }) } }
    }

    /** The page in an app that has a channel's too, which is a single thing to focus on. */
    private fun showApp() = tv.show {
        CathodeTheme {
            navController = rememberNavController()
            NavHost(navController, SearchRoute) {
                page<SearchRoute> {
                    model = viewModel { SearchModel(search, connection, createSavedStateHandle()) }
                    SearchPage(model, FakeEar(isThere = false), SearchKey(), onOpen = { card -> navController.open(card) { opened += it } })
                }
                page<ChannelRoute> {
                    val channel = remember { FocusRequester() }
                    LaunchedEffect(Unit) { channel.requestFocus() }
                    Box(Modifier.fillMaxSize().testTag("channel").focusRequester(channel).focusable())
                }
            }
        }
    }

    /** Types [text], as the keys do, and waits for what it finds. */
    private fun type(text: String) {
        tv.compose.runOnIdle { model.type(text) }
        pass(600)
    }

    private fun pass(ms: Long) {
        shadowOf(Looper.getMainLooper()).idleFor(ms, TimeUnit.MILLISECONDS)
        tv.compose.waitForIdle()
    }

    /** From g, where the keyboard opens, past the last line of keys. */
    private fun downToResults() = tv.press(Key.DirectionDown, times = 3)

    private fun assertOn(tag: String) = tv.compose.onNodeWithTag(tag).assertIsFocused()

    /** The keyboard is there with the focus on [key], and the caret after [words]. */
    private fun assertTyping(key: String, words: String) {
        tv.compose.onNode(isFocused()).assertContentDescriptionEquals(key)
        assertEquals(words, tv.compose.runOnIdle { model.words.value })
        assertTrue(hasCaret())
        assertEquals(Stage.Typing, model.stage.value)
    }

    private fun hasCaret() = runCatching { tv.drawn(CARET_ROW) { it.red > 0.8f && it.green < 0.2f } }.isSuccess

    /** To an accessibility service, that is: at first it is there too faint to be seen, for Android to get ready to draw it. */
    private fun hasKeyboard() = tv.compose.onAllNodes(hasTestTag("key 0 0")).fetchSemanticsNodes().any { it.layoutInfo.isPlaced }

    /** Where the picture of the card at [row], [card] starts, from the top. */
    private fun top(row: Int, card: Int) = tv.bounds("picture", inside = "card $row $card").top

    @Test
    fun `as you type, what is found stands under the keyboard, all alike, and leaves you on your key`() {
        show()
        type("cab")
        assertEquals(listOf(608f, 608f, 608f, 608f), List(4) { top(0, it) })
        assertEquals(List(4) { 496f }, List(4) { tv.bounds("picture", inside = "card 0 $it").width })
        assertEquals(176f, tv.bounds("picture", inside = "card 0 0").left)
        assertTyping("g", "cab")
    }

    @Test
    fun `Down from the last line brings the results up, as the keyboard goes and the headline stays`() {
        show()
        type("cab")
        val headline = tv.bounds("words")
        assertEquals(Pair(176f, 48f), headline.left to headline.top)
        downToResults()
        assertOn("card 0 0")
        assertEquals(208f, top(0, 0))
        assertEquals(headline, tv.bounds("words"))
        assertFalse(hasCaret())
        assertFalse(hasKeyboard())
        assertEquals(listOf("cab" to true), search.asked)
        assertEquals("cab", search.kept.first())
    }

    @Test
    fun `Up from the first row, and Back, lead to the keyboard as it was, and Down to the card you were on`() {
        show()
        type("cab")
        downToResults()
        tv.press(Key.DirectionRight)
        tv.press(Key.DirectionUp)
        assertTyping("Space", "cab")
        assertEquals(608f, top(0, 1))

        tv.press(Key.DirectionDown)
        assertOn("card 0 1")
        tv.back()
        assertTyping("Space", "cab")
        assertFalse(tv.left)
    }

    @Test
    fun `Up held through the rows stops at the first`() {
        show()
        type("cab")
        downToResults()
        tv.press(Key.DirectionDown)
        tv.hold(Key.DirectionUp, 1_500)
        assertOn("card 0 0")
    }

    @Test
    fun `the headline goes away with the first row, and is back with the keyboard, over the row you were at`() {
        show()
        type("cab")
        downToResults()
        tv.press(Key.DirectionDown)
        assertOn("card 1 0")
        assertTrue(tv.bounds("words").bottom < 0f, "${tv.bounds("words")}")

        tv.back()
        assertTyping("Space", "cab")
        assertEquals(48f, tv.bounds("words").top)
        assertEquals(608f, top(1, 0), 1f)
        assertTrue(tv.placed(hasTestTag("card 0 0")).isEmpty() || tv.bounds("picture", inside = "card 0 0").bottom < 552f)

        tv.press(Key.DirectionDown)
        assertOn("card 1 0")
    }

    @Test
    fun `with nothing typed Down stays on the keyboard`() {
        show()
        downToResults()
        tv.press(Key.DirectionDown)
        assertTyping("Space", "")
    }

    @Test
    fun `a suggestion is searched for, and what it finds takes the focus as it comes`() {
        val parts = MutableSharedFlow<List<CardRow<Card>>>(extraBufferCapacity = 1)
        search.found = { parts }
        show()
        pass(0)
        tv.press(Key.DirectionRight, times = 7)
        tv.compose.mainClock.autoAdvance = false // The shape that turns while it waits never ends.
        tv.press(Key.DirectionCenter)
        tv.compose.mainClock.advanceTimeBy(1_000)
        assertEquals(listOf("sourdough" to false), search.asked)
        tv.compose.onNodeWithTag("words").assertExists()
        assertEquals("sourdough", model.words.value)
        assertOn("feed")
        assertFalse(hasKeyboard())

        parts.tryEmit(SearchSamples.cabins)
        tv.compose.mainClock.advanceTimeBy(1_000)
        tv.compose.mainClock.autoAdvance = true
        assertOn("card 0 0")
        assertEquals(208f, top(0, 0))
    }

    @Test
    fun `newer results start from their first card`() {
        show()
        type("cab")
        downToResults()
        tv.press(Key.DirectionRight, times = 3)
        tv.back()
        type("i")
        tv.press(Key.DirectionDown)
        assertOn("card 0 0")
        assertEquals(176f, tv.bounds("picture", inside = "card 0 0").left)
    }

    /** Its button, Up and Back all lead to the keyboard from a page that says [title]. */
    private fun assertLeadsBack(title: String, vararg ways: () -> Unit) = ways.forEach { goes ->
        tv.compose.onNodeWithText(title).assertExists()
        assertOn("action")
        assertFalse(hasKeyboard())
        goes()
        assertTyping("Space", "cabni bye hnad")
        tv.compose.onNodeWithText(title).assertDoesNotExist()
        tv.press(Key.DirectionDown)
    }

    @Test
    fun `nothing found says so under the headline, and leads back to the words`() {
        search.found = { flowOf(emptyList()) }
        show()
        type("cabni bye hnad")
        assertTyping("g", "cabni bye hnad")
        downToResults()
        assertLeadsBack("Nothing found", { tv.press(Key.DirectionCenter) }, { tv.press(Key.DirectionUp) }, { tv.back() })
        assertEquals(listOf("cabni bye hnad" to true, "cabni bye hnad" to false), search.asked.take(2))
        val words = tv.bounds("words")
        assertTrue(tv.bounds("message shape").top > words.bottom, "$words")
    }

    @Test
    fun `an error says so in the same place, and OK tries again`() {
        search.found = { flow { throw IOException("A search failed") } }
        show()
        type("cabni bye hnad")
        downToResults()
        assertLeadsBack("Something went wrong", { tv.press(Key.DirectionUp) }, { tv.back() })

        search.found = { flowOf(SearchSamples.cabins) }
        tv.press(Key.DirectionCenter)
        assertOn("card 0 0")
    }

    @Test
    fun `without a connection it says so, and searches once that is back`() {
        search.found = { flow { throw IOException("A search failed") } }
        connection.online.value = false
        show()
        type("cabni bye hnad")
        downToResults()
        assertLeadsBack("You're offline", { tv.press(Key.DirectionUp) }, { tv.back() })

        search.found = { flowOf(SearchSamples.cabins) }
        connection.online.value = true
        pass(0)
        assertOn("card 0 0")
    }

    @Test
    fun `a result opened and left finds the same words, rows and card`() {
        val channel = Channel("slow timber", "Slow Timber", "412K subscribers", null)
        search.found = { flowOf(listOf(CardRow("", SearchSamples.cabins.first().cards + channel))) }
        showApp()
        pass(0)
        type("cab")
        downToResults()
        tv.press(Key.DirectionRight, times = 4)
        assertOn("card 0 4")
        val place = tv.bounds("picture", inside = "card 0 4")

        tv.press(Key.DirectionCenter)
        assertOn("channel")
        tv.back()
        assertOn("card 0 4")
        assertEquals(place, tv.bounds("picture", inside = "card 0 4"))
        assertEquals("cab", model.words.value)
        assertEquals(listOf("cab" to true), search.asked)
        assertFalse(hasKeyboard())

        tv.press(Key.DirectionLeft)
        tv.press(Key.DirectionCenter)
        assertEquals(listOf<Card>(SearchSamples.cabins.first().cards[3]), opened)
    }

    @Test
    fun `an app that had to stop comes back at the results, on the same card`() {
        show()
        type("cab")
        downToResults()
        tv.press(Key.DirectionDown)
        tv.press(Key.DirectionRight)
        assertOn("card 1 1")
        tv.restore()
        assertOn("card 1 1")
    }

    @Test
    fun `results that come while you are on a suggestion leave you there`() {
        show()
        pass(0)
        tv.press(Key.DirectionRight, times = 7)
        type("s")
        assertTrue(tv.placed(hasTestTag("card 0 0")).isNotEmpty())
        tv.compose.onNode(isFocused()).assertContentDescriptionEquals("sourdough")
    }

    private companion object {
        /** Where the headline is, and nothing else that is red. */
        val CARET_ROW = Rect(170f, 100f, 1824f, 104f)
    }
}
