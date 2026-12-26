package io.github.andrianleah.cathode.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import io.github.andrianleah.cathode.core.designsystem.component.CardSize
import io.github.andrianleah.cathode.core.designsystem.component.LocalCardSize
import io.github.andrianleah.cathode.core.designsystem.component.Rail
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.model.AccountsState
import io.github.andrianleah.cathode.core.model.Feeds
import io.github.andrianleah.cathode.core.model.Video
import io.github.andrianleah.cathode.core.testing.AccountSamples.maya
import io.github.andrianleah.cathode.core.testing.FakeAccounts
import io.github.andrianleah.cathode.core.testing.FakeConnection
import io.github.andrianleah.cathode.core.testing.RailSamples
import io.github.andrianleah.cathode.core.testing.Samples
import io.github.andrianleah.cathode.core.testing.TvRule
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.take
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class HomePageTest {
    @get:Rule val tv = TvRule()

    private val opened = mutableListOf<Video>()

    private val there = MutableStateFlow(true) // Whether the service has answered.
    private var suggested = Samples.home
    private val accounts = FakeAccounts()
    private var cards by mutableStateOf(CardSize.Default)
    private var signIns = 0
    private val model by lazy {
        val feeds = object : Feeds {
            override fun home() = there.filter { it }.map { suggested }.take(1)
            override fun live() = flowOf(Samples.live)
        }
        HomeViewModel(feeds, accounts, FakeConnection())
    }

    @Composable
    private fun Page() = CompositionLocalProvider(LocalCardSize provides cards) {
        HomePage(model, onOpen = { opened += it }, onSignIn = { signIns++ })
    }

    private fun show() = tv.show {
        CathodeTheme {
            Page()
            Rail(RailSamples.english, selected = 2, open = false, onSelect = {})
        }
    }

    @Test
    fun `with nothing suggested it invites to sign in over what is live, as drawing 38`() {
        suggested = emptyList()
        show()
        tv.compose.onNodeWithTag("card 0 0").assertIsFocused()
        tv.compose.onNodeWithText("Sign in, and Home fills with videos for you").assertExists()
        assertEquals(794f, tv.bounds("action").left, 2f)
        assertEquals(88f, tv.bounds("action").center.y, 1f)
        tv.waitForTone(Rect(500f, 700f, 520f, 720f))
        tv.savePicture("38-home-signed-out-and-empty")

        tv.press(Key.DirectionUp)
        tv.compose.onNodeWithTag("action").assertIsFocused()
        tv.press(Key.DirectionCenter)
        assertEquals(1, signIns)
        assertEquals(emptyList(), opened)
    }

    @Test
    fun `Back on the invitation goes to the first card, and from there leaves`() {
        suggested = emptyList()
        show()
        tv.press(Key.DirectionUp)

        assertBackGoesToTheFirstCardAndThenLeaves()
    }

    @Test
    fun `with something suggested there is no invitation`() {
        show()

        tv.compose.onNodeWithTag("action").assertDoesNotExist()
        assertEquals(152f, tv.bounds("picture", inside = "card 0 0").top, 1f)
    }

    @Test
    fun `an account whose sign-in no longer works is asked for again`() {
        suggested = emptyList()
        accounts.state.value = AccountsState.Known(listOf(maya), maya, expired = true)
        show()

        tv.compose.onNodeWithText("Sign in again, and Home fills with videos for you").assertExists()
    }

    /** How wide the cards are that are there. */
    private fun cardWidths(): Set<Int> =
        (0..1).flatMap { row -> (0..3).flatMap { tv.placed(hasTestTag("card $row $it")) } }.map { it.size.width }.toSet()

    @Test
    fun `Compact cards are there from the first frame, and never the others`() {
        cards = CardSize.Compact
        tv.compose.mainClock.autoAdvance = false
        show()
        val widths = List(20) { cardWidths().also { tv.compose.mainClock.advanceTimeByFrame() } }
        assertEquals(setOf(380), widths.first())
        assertEquals(setOf(setOf(380)), widths.toSet())
    }

    @Test
    fun `what is live, shown in place of Home, has them too`() {
        suggested = emptyList()
        cards = CardSize.Compact
        show()
        assertEquals(setOf(380), cardWidths())
        tv.compose.onNodeWithTag("action").assertExists()
    }

    @Test
    fun `as Compact cards go on or off, the focus stays on its card`() {
        show()
        assertEquals(setOf(496), cardWidths())
        tv.press(Key.DirectionDown)
        tv.press(Key.DirectionRight, times = 2)

        for ((size, width) in listOf(CardSize.Compact to 380, CardSize.Default to 496)) {
            tv.compose.runOnIdle { cards = size }
            assertEquals(setOf(width), cardWidths())
            tv.compose.onNodeWithTag("card 1 2").assertIsFocused()
            assertEquals(152f, tv.bounds("picture", inside = "card 1 2").top, 1f)
        }
    }

    @Test
    fun `turned on in Settings, Compact cards come back to the card that was left`() {
        var home by mutableStateOf(true)
        tv.show {
            CathodeTheme {
                val pages = rememberSaveableStateHolder() // As the navigation keeps what a page has saved.
                if (home) pages.SaveableStateProvider("home") { Page() }
            }
        }
        tv.press(Key.DirectionDown)
        tv.press(Key.DirectionRight, times = 2)

        tv.compose.runOnIdle { home = false }
        tv.compose.runOnIdle { cards = CardSize.Compact }
        tv.compose.runOnIdle { home = true }

        assertCompactOnItsCard()
    }

    @Test
    fun `so it does in an app that had to stop`() {
        cards = CardSize.Compact
        show()
        tv.press(Key.DirectionDown)
        tv.press(Key.DirectionRight, times = 2)
        val place = tv.bounds("card 1 2")

        tv.restore()

        assertCompactOnItsCard()
        assertEquals(place, tv.bounds("card 1 2"))
    }

    private fun assertCompactOnItsCard() {
        tv.compose.onNodeWithTag("card 1 2").assertIsFocused()
        assertEquals(setOf(380), cardWidths())
        assertEquals(152f, tv.bounds("picture", inside = "card 1 2").top, 1f)
    }

    @Test
    fun `OK opens the video, once`() {
        show()
        tv.press(Key.DirectionRight)
        tv.press(Key.DirectionCenter)
        assertEquals(listOf(Samples.home[0].cards[1]), opened)
    }

    @Test
    fun `Back goes to the first card, and from there leaves`() {
        show()
        tv.press(Key.DirectionDown)
        tv.press(Key.DirectionRight)
        tv.back()
        tv.compose.onNodeWithTag("card 0 0").assertIsFocused()
        assertEquals(false, tv.left)

        tv.back()
        assertEquals(true, tv.left)
    }

    @Test
    fun `Back does so from the first row too`() {
        show()
        tv.press(Key.DirectionRight, times = 3)

        assertBackGoesToTheFirstCardAndThenLeaves()
    }

    @Test
    fun `and in an app that had to stop`() {
        show()
        tv.press(Key.DirectionRight, times = 3)
        tv.restore()
        tv.compose.onNodeWithTag("card 0 3").assertIsFocused()

        assertBackGoesToTheFirstCardAndThenLeaves()
    }

    @Test
    fun `once the page has loaded again Back leaves, as it starts from its first card`() {
        show()
        tv.press(Key.DirectionDown)
        tv.press(Key.DirectionUp)
        tv.press(Key.DirectionRight, times = 3)
        tv.compose.mainClock.autoAdvance = false // While it waits the page turns for ever.
        tv.compose.runOnUiThread { there.value = false; model.feed.reload() }
        tv.compose.mainClock.advanceTimeBy(100)
        there.value = true
        tv.compose.mainClock.advanceTimeBy(1_000)
        tv.compose.mainClock.autoAdvance = true
        tv.compose.onNodeWithTag("card 0 0").assertIsFocused()

        tv.back()

        assertEquals(true, tv.left)
    }

    private fun assertBackGoesToTheFirstCardAndThenLeaves() {
        tv.back()
        tv.compose.onNodeWithTag("card 0 0").assertIsFocused()
        assertEquals(false, tv.left)

        tv.back()
        assertEquals(true, tv.left)
    }
}
