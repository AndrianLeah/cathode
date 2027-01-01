package io.github.andrianleah.cathode.core.feed

import androidx.activity.FullyDrawnReporter
import androidx.activity.FullyDrawnReporterOwner
import androidx.activity.compose.LocalFullyDrawnReporterOwner
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.andrianleah.cathode.core.designsystem.component.CardSize
import io.github.andrianleah.cathode.core.designsystem.component.LocalCardSize
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.model.Video
import io.github.andrianleah.cathode.core.model.VideoRow
import io.github.andrianleah.cathode.core.testing.FakeConnection
import io.github.andrianleah.cathode.core.testing.FakeScreen
import io.github.andrianleah.cathode.core.testing.TvRule
import kotlin.test.assertEquals
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.transformWhile
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FeedPageTest {
    @get:Rule val tv = TvRule()

    private val parts = MutableSharedFlow<List<VideoRow>?>(extraBufferCapacity = 8) // Null ends the load.
    private val connection = FakeConnection()
    private val aside = FocusRequester()
    private val opened = mutableListOf<Video>()
    private var loads = 0
    private var clock = 0L
    private lateinit var loader: FeedLoader<Video>

    private val rows = List(3) { row -> VideoRow("row $row", List(6) { Video("$row $it", "$row $it", "", "", null, null, null) }) }

    private val screen = FakeScreen()

    /** What hears that the page shows, as the app's screen does. */
    private val drawn = object : FullyDrawnReporterOwner {
        override val fullyDrawnReporter = FullyDrawnReporter({ it.run() }) {}
    }

    /** How large what is around the page has its cards. */
    private var cards by mutableStateOf(CardSize.Default)

    private fun load() = FeedLoader(
        source = { loads++; parts.transformWhile { if (it != null) emit(it); it != null } },
        connection = connection,
        scope = CoroutineScope(Dispatchers.Main.immediate),
        now = { clock },
    )

    private fun show(state: @Composable () -> RowsState) {
        loader = load()
        tv.show {
            CompositionLocalProvider(
                LocalLifecycleOwner provides screen, LocalCardSize provides cards, LocalFullyDrawnReporterOwner provides drawn,
            ) {
                CathodeTheme {
                    FeedPage(loader, onOpen = { opened += it }, state = state())
                    Box(Modifier.size(10.dp).focusRequester(aside).focusable().testTag("aside"))
                }
            }
        }
    }

    /** While it waits the page turns for ever, so the clock moves by hand. */
    private fun send(rows: List<VideoRow>?) {
        parts.tryEmit(rows)
        tv.compose.mainClock.advanceTimeBy(1_000)
    }

    private fun waiting(state: @Composable () -> RowsState = { rememberRowsState() }, block: () -> Unit) {
        tv.compose.mainClock.autoAdvance = false
        show(state)
        tv.compose.mainClock.advanceTimeBy(100)
        block()
    }

    @Test
    fun `while it waits the focus is on the page, and OK does nothing`() = waiting {
        tv.compose.onNodeWithTag("feed").assertIsFocused()
        tv.press(Key.DirectionCenter)
        assertEquals(1, loads)
        assertEquals(emptyList(), opened)

        send(rows)
        tv.compose.onNodeWithTag("card 0 0").assertIsFocused()
        tv.press(Key.DirectionCenter)
        tv.compose.mainClock.advanceTimeBy(100)
        assertEquals(listOf("0 0"), opened.map { it.id })
    }

    /** Android waits for this to know that Cathode has started, and so does the opening over the first page. */
    @Test
    fun `it says that it shows once its rows are there, not while they are on their way`() = waiting {
        assertEquals(false, drawn.fullyDrawnReporter.isFullyDrawnReported)

        send(rows)
        assertEquals(true, drawn.fullyDrawnReporter.isFullyDrawnReported)
    }

    @Test
    fun `it says so too when there is nothing to show`() = waiting {
        send(null)
        assertEquals(true, drawn.fullyDrawnReporter.isFullyDrawnReported)
    }

    /** How wide the cards are that are there and at rest. */
    private fun widths() = (0..1).flatMap { row -> (0..3).flatMap { tv.placed(hasTestTag("card $row $it")) } }.map { it.size.width }.toSet()

    @Test
    fun `its cards are as large as what is around it has them, and follow it, the focus on its own`() = waiting {
        cards = CardSize.Compact
        send(rows)
        assertEquals(setOf(380), widths())
        tv.press(Key.DirectionDown)
        tv.press(Key.DirectionRight, times = 2)
        tv.compose.mainClock.advanceTimeBy(1_000)

        for ((size, width) in listOf(CardSize.Default to 496, CardSize.Compact to 380)) {
            tv.compose.runOnIdle {
                cards = size
                Snapshot.sendApplyNotifications()
            }
            tv.compose.mainClock.advanceTimeBy(1_000)
            assertEquals(setOf(width), widths())
            tv.compose.onNodeWithTag("card 1 2").assertIsFocused()
        }
    }

    @Test
    fun `rows that arrive while the focus is elsewhere leave it there`() = waiting {
        aside.requestFocus()
        tv.compose.mainClock.advanceTimeBy(100)

        send(rows)

        tv.compose.onNodeWithTag("aside").assertIsFocused()
    }

    @Test
    fun `offline it says so, and Try again loads`() = waiting {
        connection.online.value = false
        send(null)
        tv.compose.onNodeWithText("You're offline").assertExists()
        tv.compose.onNodeWithText("Cathode picks up where you left off when the connection is back.").assertExists()
        tv.compose.onNodeWithTag("action").assertIsFocused()

        tv.press(Key.DirectionCenter)
        tv.compose.mainClock.advanceTimeBy(100)

        assertEquals(2, loads)
        tv.compose.onNodeWithTag("feed").assertIsFocused()
    }

    @Test
    fun `an error says what to do`() = waiting {
        send(null)
        tv.compose.onNodeWithText("Something went wrong").assertExists()
        tv.compose.onNodeWithText("Try again in a moment. If it keeps happening, restart Cathode.").assertExists()
        tv.compose.onNodeWithText("Try again").assertExists()
    }

    @Test
    fun `a message that comes while the focus is elsewhere leaves it there`() = waiting {
        aside.requestFocus()
        tv.compose.mainClock.advanceTimeBy(100)

        send(null)

        tv.compose.onNodeWithText("Something went wrong").assertExists()
        tv.compose.onNodeWithTag("aside").assertIsFocused()
    }

    @Test
    fun `a page loaded again starts from its first card`() = waiting {
        send(rows)
        tv.press(Key.DirectionDown, times = 2)
        tv.press(Key.DirectionRight)
        tv.compose.mainClock.advanceTimeBy(1_000)
        tv.compose.onNodeWithTag("card 2 1").assertIsFocused()

        loader.reload()
        tv.compose.mainClock.advanceTimeBy(100)
        send(rows)

        tv.compose.onNodeWithTag("card 0 0").assertIsFocused()
    }

    @Test
    fun `other rows on the same page start from their first card`() {
        var of by mutableStateOf("some")
        waiting({ rememberRowsState(of) }) {
            send(rows)
            tv.press(Key.DirectionDown)
            tv.compose.mainClock.advanceTimeBy(1_000)
            tv.compose.onNodeWithTag("card 1 0").assertIsFocused()

            of = "others"
            Snapshot.sendApplyNotifications()
            tv.compose.mainClock.advanceTimeBy(1_000)
            tv.compose.onNodeWithTag("card 0 0").assertIsFocused()
        }
    }

    @Test
    fun `an app that had to stop loads its rows again, and comes back on the same card`() {
        val saved = listOf(1, 0, 3, 0) // The second row, and in it the fourth card.
        waiting(state = { rememberCoroutineScope().let { remember { RowsState(it, saved) } } }) {
            tv.compose.onNodeWithTag("feed").assertIsFocused()

            send(rows)

            tv.compose.onNodeWithTag("card 1 3").assertIsFocused()
        }
    }

    /** The fifth row, and in it the third card. */
    private val fifthRow = listOf(4, 0, 0, 0, 0, 2)
    private val six = List(6) { row -> rows[0].copy(title = "row $row") }

    private fun comingBack(block: () -> Unit) =
        waiting(state = { rememberCoroutineScope().let { remember { RowsState(it, fifthRow) } }.also { state = it } }, block)

    private lateinit var state: RowsState

    @Test
    fun `it does so when that card's row comes later than the first`() = comingBack {
        send(six.take(2))
        tv.compose.onNodeWithTag("card 1 0").assertIsFocused()
        send(six.take(4))
        send(six)

        tv.compose.onNodeWithTag("card 4 2").assertIsFocused()
        assertEquals(152f, tv.bounds("picture", inside = "card 4 2").top, 1f)
        tv.press(Key.DirectionUp)
        tv.compose.mainClock.advanceTimeBy(1_000)
        tv.compose.onNodeWithTag("card 3 0").assertIsFocused()
    }

    @Test
    fun `unless you have moved meanwhile`() = comingBack {
        send(six.take(2))
        tv.press(Key.DirectionRight)
        send(six)

        tv.compose.onNodeWithTag("card 1 1").assertIsFocused()
    }

    @Test
    fun `and it leaves the focus where it is, if that is elsewhere`() = comingBack {
        send(six.take(2))
        tv.compose.runOnUiThread { aside.requestFocus() }
        send(six)

        tv.compose.onNodeWithTag("aside").assertIsFocused()
        assertEquals(4, state.activeRow)
    }

    @Test
    fun `stopped again before its rows are there, it still knows the card`() = comingBack {
        assertEquals(fifthRow, state.save())
        send(six.take(2))
        assertEquals(fifthRow, state.save())
    }

    @Test
    fun `a page on its way can go back to its start, from where it was`() {
        lateinit var state: RowsState
        waiting(state = { rememberCoroutineScope().let { remember { RowsState(it, listOf(0, 3)) } }.also { state = it } }) {
            assertEquals(false, state.atStart)

            state.toStart()

            assertEquals(true, state.atStart)
            send(rows)
            tv.compose.onNodeWithTag("card 0 0").assertIsFocused()
        }
    }

    @Test
    fun `a page you come back to after an hour loads again`() = waiting {
        send(rows)
        screen.leave()
        clock += 60 * 60 * 1000 + 1
        assertEquals(1, loads)

        screen.comeBack()
        tv.compose.mainClock.advanceTimeBy(100)

        assertEquals(2, loads)
        tv.compose.onNodeWithTag("feed").assertIsFocused()
    }
}
