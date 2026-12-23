package io.github.andrianleah.cathode.core.feed

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import io.github.andrianleah.cathode.core.designsystem.R
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.model.Video
import io.github.andrianleah.cathode.core.model.VideoRow
import io.github.andrianleah.cathode.core.testing.FakeConnection
import io.github.andrianleah.cathode.core.testing.TvRule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.transformWhile
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A page of rows whose top is there from the start, whatever comes under it. */
@RunWith(RobolectricTestRunner::class)
class HeaderTest {
    @get:Rule val tv = TvRule()

    private val parts = MutableSharedFlow<List<VideoRow>?>(extraBufferCapacity = 8) // Null ends the load.
    private val connection = FakeConnection()
    private var breaks = false
    private val loader = FeedLoader(
        source = { parts.transformWhile { if (it != null) emit(it); it != null }.onCompletion { if (breaks) throw IOException() } },
        connection = connection,
        scope = CoroutineScope(Dispatchers.Main.immediate),
        now = { 0 },
    )
    private val rows = List(3) { row -> VideoRow("row $row", List(6) { Video("$row $it", "$row $it", "", "", null, null, null) }) }
    private var above by mutableStateOf(header(takesFocus = true))
    private lateinit var state: RowsState
    private var empty = EmptyText("Nothing", "Not yet.", R.drawable.symbol_schedule)
    private var resting by mutableStateOf(false)
    private val page = FocusRequester()
    private val aside = FocusRequester()

    /** The keys the page had no use for. */
    private val passed = mutableListOf<Key>()

    /** 200 px of it, with a button that is there or not. */
    private fun header(takesFocus: Boolean) = Above(100.dp, takesFocus, always = true) { focus ->
        Box(Modifier.size(200.dp, 80.dp).testTag("header")) {
            if (takesFocus) Box(focus.size(40.dp, 20.dp).testTag("button").focusable())
        }
    }

    /** While it waits the page turns for ever, so the clock moves by hand. */
    private fun show(block: () -> Unit) {
        tv.compose.mainClock.autoAdvance = false
        tv.show {
            CathodeTheme {
                state = rememberRowsState()
                Box(Modifier.onKeyEvent { event -> event.type == KeyEventType.KeyDown && passed.add(event.key) }) {
                    FeedPage(loader, onOpen = {}, Modifier.focusRequester(page), state, above, empty, resting)
                    Box(Modifier.size(10.dp).focusRequester(aside).focusable().testTag("aside"))
                }
            }
        }
        pass(100)
        block()
    }

    private fun pass(ms: Long = 1_000) = tv.compose.mainClock.advanceTimeBy(ms)

    private fun send(rows: List<VideoRow>?) {
        parts.tryEmit(rows)
        pass()
    }

    /** With the clock stopped, Compose hears of the change only when told. */
    private fun change(above: Above) {
        this.above = above
        Snapshot.sendApplyNotifications()
        pass()
    }

    private fun press(key: Key) {
        tv.press(key)
        pass()
    }

    private fun assertFocused(tag: String) = tv.compose.onNodeWithTag(tag).assertIsFocused()

    private fun height(card: String) = tv.bounds("picture", inside = card).height

    private fun assertHeaderInPlace() = assertEquals(48f, tv.bounds("header").top, 1f)

    @Test
    fun `it is there while the rows are on their way, and stays where it is as they come`() = show {
        assertHeaderInPlace()
        assertFocused("feed")

        send(rows)

        assertHeaderInPlace()
        assertFocused("card 0 0")
        assertEquals(48f + 200f + 104f, tv.bounds("picture", inside = "card 0 0").top, 1f)
    }

    @Test
    fun `the focus on it stays there as the rows come, and none of them looks it`() = show {
        press(Key.DirectionUp)
        assertFocused("button")

        send(rows)

        assertFocused("button")
        assertEquals(279f, height("card 0 0"), 1f)

        press(Key.DirectionDown)
        assertFocused("card 0 0")
        assertEquals(329f, height("card 0 0"), 1f)
    }

    @Test
    fun `Up and Down go between it and the first row, and it goes away with that`() = show {
        send(rows)
        press(Key.DirectionRight)
        press(Key.DirectionUp)
        assertFocused("button")

        press(Key.DirectionDown)
        assertFocused("card 0 1")

        press(Key.DirectionDown)
        assertTrue(tv.bounds("header").bottom < 0f)
        assertEquals(152f, tv.bounds("picture", inside = "card 1 0").top, 1f)
    }

    @Test
    fun `without anything in it for the focus, Up is for the page around`() {
        above = header(takesFocus = false)
        show {
            press(Key.DirectionUp)
            send(rows)
            press(Key.DirectionUp)

            assertEquals(listOf(Key.DirectionUp, Key.DirectionUp), passed)
            assertFocused("card 0 0")
        }
    }

    @Test
    fun `its button comes later without moving anything, and goes without taking the focus along`() {
        above = header(takesFocus = false)
        show {
            send(rows)
            change(header(takesFocus = true))
            assertFocused("card 0 0")
            assertEquals(352f, tv.bounds("picture", inside = "card 0 0").top, 1f)

            press(Key.DirectionUp)
            assertFocused("button")
            change(header(takesFocus = false))

            assertFocused("card 0 0")
            assertEquals(329f, height("card 0 0"), 1f)
        }
    }

    @Test
    fun `what could not be read is said under it, and the focus goes from one to the other`() = show {
        breaks = true
        send(null)

        assertHeaderInPlace()
        tv.compose.onNodeWithText("Something went wrong").assertExists()
        assertTrue(tv.bounds("message shape").top > tv.bounds("header").bottom)
        assertFocused("action")

        press(Key.DirectionUp)
        assertFocused("button")
        press(Key.DirectionDown)
        assertFocused("action")
    }

    @Test
    fun `an offline page says so under it`() = show {
        connection.online.value = false
        send(null)

        assertHeaderInPlace()
        tv.compose.onNodeWithText("You're offline").assertExists()
    }

    @Test
    fun `a page with nothing says it in its own words, and the focus goes to the header`() = show {
        send(emptyList())
        send(null)

        assertHeaderInPlace()
        tv.compose.onNodeWithText("Nothing").assertExists()
        tv.compose.onNodeWithText("Not yet.").assertExists()
        assertFocused("button")
    }

    @Test
    fun `with nothing there that takes the focus, it waits on the page, so that no key is lost`() {
        above = header(takesFocus = false)
        show {
            send(null)
            loader.reload()
            pass(100)
            send(emptyList())
            send(null)

            assertFocused("feed")
        }
    }

    @Test
    fun `loaded again with the focus on it, it keeps the focus`() = show {
        send(rows)
        press(Key.DirectionUp)

        loader.reload()
        pass(100)
        assertFocused("button")
        send(rows)

        assertFocused("button")
        assertEquals(279f, height("card 0 0"), 1f)
    }

    @Test
    fun `a page with nothing may have a button that does something about it`() {
        var pressed = 0
        above = header(takesFocus = false)
        empty = empty.copy(action = "Look elsewhere", onAction = { pressed++ })
        show {
            send(null)
            assertFocused("action")
            tv.compose.onNodeWithText("Look elsewhere").assertExists()
            press(Key.DirectionCenter)
            assertEquals(1, pressed)
        }
    }

    @Test
    fun `while its rows rest nothing on the page takes the focus`() = show {
        send(rows)
        aside.requestFocus()
        resting = true
        Snapshot.sendApplyNotifications()
        pass()
        assertEquals(279f, height("card 0 0"), 1f)
        page.requestFocus()
        pass()
        assertFocused("aside")
    }
}
