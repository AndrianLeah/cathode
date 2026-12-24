package io.github.andrianleah.cathode.core.feed

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.testing.Samples
import io.github.andrianleah.cathode.core.testing.TvRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Rows with something above the first that takes the focus too. */
@RunWith(RobolectricTestRunner::class)
class AboveTest {
    @get:Rule val tv = TvRule()

    private var above by mutableStateOf<Above?>(
        Above(64.dp) { focus -> Box(focus.size(40.dp, 20.dp).testTag("above").focusable()) },
    )
    private lateinit var state: RowsState
    private val nearEnds = mutableListOf<Int>()

    /** The keys the rows had no use for. */
    private val passed = mutableListOf<Key>()

    private fun show() = tv.show {
        CathodeTheme {
            state = rememberRowsState()
            Box(Modifier.onKeyEvent { event -> event.type == KeyEventType.KeyDown && passed.add(event.key) }) {
                VideoRows(Samples.home, state, onOpen = {}, onNearEnd = { nearEnds += it }, above = above)
            }
        }
    }

    private fun assertFocused(tag: String) = tv.compose.onNodeWithTag(tag).assertIsFocused()

    /** How tall the picture of a card of the first row is: 329 with the focus, 279 without. */
    private fun height(card: Int) = tv.bounds("picture", inside = "card 0 $card").height

    @Test
    fun `a step makes no card again but the one that takes the focus, with something above too`() {
        show()
        val there = listOf(Key.DirectionRight, Key.DirectionLeft, Key.DirectionDown, Key.DirectionUp)
        there.forEach { tv.press(it) } // The first time, what they lead to comes.
        tv.compose.waitForIdle()
        there.forEach { key ->
            assertEquals(2, tv.composed("CardInRow") { tv.press(key).also { tv.compose.waitForIdle() } }, "$key")
        }
    }

    @Test
    fun `it stands over the first row, whose first card has the focus`() {
        show()

        assertFocused("card 0 0")
        assertEquals(48f, tv.bounds("above").top, 1f)
        assertEquals(152f + 128f, tv.bounds("picture", inside = "card 0 0").top, 1f)
    }

    @Test
    fun `Up goes to it and Down back to the same card, which has no focus meanwhile`() {
        show()
        tv.press(Key.DirectionRight)

        tv.press(Key.DirectionUp)

        assertFocused("above")
        assertEquals(279f, height(card = 1), 1f)
        assertFalse(state.atStart)

        tv.press(Key.DirectionDown)
        assertFocused("card 0 1")
        assertEquals(329f, height(card = 1), 1f)
    }

    @Test
    fun `while it has the focus the first row's title steps back, as those of the other rows`() {
        show()
        val title = Rect(176f, 176f, 900f, 240f)
        fun height() = tv.drawn(title) { it.red > 0.4f }.height
        val large = height()

        tv.press(Key.DirectionUp)
        assertTrue(height() < 0.8f * large, "from $large to ${height()}")

        tv.press(Key.DirectionDown)
        assertEquals(large, height())
    }

    @Test
    fun `on it Left and Up are for the page around, and Right does nothing`() {
        show()
        tv.press(Key.DirectionRight)
        tv.press(Key.DirectionUp)
        nearEnds.clear()

        listOf(Key.DirectionLeft, Key.DirectionUp, Key.DirectionRight).forEach { tv.press(it) }

        assertEquals(listOf(Key.DirectionLeft, Key.DirectionUp), passed)
        assertFocused("above")
        assertEquals(emptyList(), nearEnds)
        assertEquals(1, state.activeCard(0))
    }

    @Test
    fun `it goes away with the first row, and the second stands where it always does`() {
        show()
        tv.press(Key.DirectionDown)

        assertEquals(152f, tv.bounds("picture", inside = "card 1 0").top, 1f)
        assertTrue(tv.bounds("above").bottom < 0f)

        tv.press(Key.DirectionUp, times = 2)
        assertFocused("above")
        assertEquals(48f, tv.bounds("above").top, 1f)
    }

    @Test
    fun `with nothing in it that takes the focus, Up is for the page around`() {
        above = Above(64.dp, takesFocus = false) { Box(Modifier.size(40.dp, 20.dp).testTag("above")) }
        show()
        assertEquals(152f + 128f, tv.bounds("picture", inside = "card 0 0").top, 1f)

        tv.press(Key.DirectionUp)

        assertEquals(listOf(Key.DirectionUp), passed)
        assertFocused("card 0 0")
    }

    @Test
    fun `once nothing in it takes the focus any more, that goes to the card`() {
        show()
        tv.press(Key.DirectionUp)

        above = Above(64.dp, takesFocus = false) {}

        assertFocused("card 0 0")
        assertEquals(152f + 128f, tv.bounds("picture", inside = "card 0 0").top, 1f)
    }

    @Test
    fun `a held Up ends on it`() {
        show()
        tv.press(Key.DirectionDown)
        tv.hold(Key.DirectionUp, 1_000)

        assertFocused("above")
    }

    @Test
    fun `back to the start leaves it for the first card`() {
        show()
        tv.press(Key.DirectionUp)

        tv.compose.runOnUiThread { state.toStart() }

        assertFocused("card 0 0")
        assertTrue(state.atStart)
    }

    @Test
    fun `an app that had to stop comes back on it`() {
        show()
        tv.press(Key.DirectionUp)

        tv.restore()

        assertFocused("above")
    }

    @Test
    fun `gone while it has the focus, it leaves it to the card`() {
        show()
        tv.press(Key.DirectionUp)

        above = null

        assertFocused("card 0 0")
        assertEquals(329f, height(card = 0), 1f)
        assertEquals(152f, tv.bounds("picture", inside = "card 0 0").top, 1f)
    }

    @Test
    fun `gone for good while the app was stopped, the first card has the focus`() {
        show()
        tv.press(Key.DirectionUp)
        above = null
        tv.press(Key.DirectionRight)

        tv.restore()

        assertFocused("card 0 1")
    }
}
