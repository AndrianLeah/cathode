package io.github.andrianleah.cathode.core.feed

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.model.Badge
import io.github.andrianleah.cathode.core.model.Video
import io.github.andrianleah.cathode.core.model.VideoRow
import io.github.andrianleah.cathode.core.testing.Samples
import io.github.andrianleah.cathode.core.testing.TvRule
import io.github.andrianleah.cathode.core.testing.assertNear
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class VideoRowsTest {
    @get:Rule val tv = TvRule()

    private var rows by mutableStateOf(Samples.home)
    private lateinit var state: RowsState
    private val opened = mutableListOf<Video>()
    private val nearEnds = mutableStateListOf<Int>()

    private fun video(id: String, watched: Float? = null) =
        Video(id, "Video $id", "Channel", "1K views", Badge.Text("1:00"), watched, null)

    private fun row(title: String, count: Int, from: Int = 0) =
        VideoRow(title, List(count) { video("$title ${it + from}") })

    private fun show(rows: List<VideoRow> = this.rows) {
        this.rows = rows
        tv.show {
            CathodeTheme {
                state = rememberRowsState()
                VideoRows(this.rows, state, onOpen = { opened += it }, onNearEnd = { nearEnds += it })
            }
        }
    }

    private fun picture(row: Int, card: Int) = tv.bounds("picture", inside = card(row, card))

    private fun card(row: Int, card: Int) = "card $row $card"

    private fun assertFocused(row: Int, card: Int) {
        tv.compose.onNodeWithTag(card(row, card)).assertIsFocused()
        assertEquals(row to card, tv.compose.runOnIdle { state.activeRow to state.activeCard(state.activeRow) })
    }

    @Test
    fun `the first card takes the focus, and Right moves it as drawn`() {
        show()
        assertFocused(0, 0)
        assertNear(Rect(176f, 152f, 760f, 481f), picture(0, 0))

        tv.press(Key.DirectionRight)

        assertFocused(0, 1)
        assertNear(Rect(176f, 152f, 672f, 431f), picture(0, 0))
        assertNear(Rect(712f, 152f, 1296f, 481f), picture(0, 1))
        assertEquals(1336f, picture(0, 2).left, 1f)
        assertEquals(1872f, picture(0, 3).left, 1f)
        assertEquals(841f, picture(1, 0).top, 1f)
        assertEquals(712f, picture(1, 1).left, 1f)
    }

    @Test
    fun `a row nobody has started is nearer to the next one`() {
        show(listOf(row("a", 4), row("b", 4)))

        assertEquals(813f, picture(1, 0).top, 1f)
    }

    @Test
    fun `from the third card on the focus stays in the second place, until the row ends`() {
        show(listOf(row("a", 6)))
        tv.press(Key.DirectionRight, times = 2)
        assertEquals(712f, picture(0, 2).left, 1f)
        tv.press(Key.DirectionRight, times = 2)
        assertEquals(712f, picture(0, 4).left, 1f)
        // Nothing shows beside the rail: not the cards that went by.
        assertTrue(runCatching { tv.drawn(Rect(0f, 130f, 164f, 760f)) { it.red > 0.05f } }.isFailure)

        tv.press(Key.DirectionRight)

        assertFocused(0, 5)
        assertEquals(1824f, picture(0, 5).right, 1f)
    }

    @Test
    fun `Right and Left never leave their row`() {
        show(listOf(row("a", 2), row("b", 4)))
        tv.press(Key.DirectionRight, times = 5)
        assertFocused(0, 1)

        tv.press(Key.DirectionLeft, times = 5)
        assertFocused(0, 0)
    }

    @Test
    fun `each row remembers its card`() {
        show(listOf(row("a", 5), row("b", 5), row("c", 5)))
        tv.press(Key.DirectionRight, times = 3)
        tv.press(Key.DirectionDown)
        assertFocused(1, 0)
        assertEquals(152f, picture(1, 0).top, 1f)

        tv.press(Key.DirectionRight)
        tv.press(Key.DirectionUp)
        assertFocused(0, 3)

        tv.press(Key.DirectionDown)
        assertFocused(1, 1)
        tv.press(Key.DirectionDown, times = 4)
        assertFocused(2, 0)
        assertEquals(152f, picture(2, 0).top, 1f)
    }

    @Test
    fun `a held key never loses the focus`() {
        show(listOf(row("a", 40), row("b", 4)))
        tv.compose.mainClock.autoAdvance = false
        repeat(20) {
            tv.press(Key.DirectionRight)
            tv.compose.onAllNodes(isFocused()).assertCountEquals(1)
        }
        tv.compose.mainClock.autoAdvance = true

        assertFocused(0, 20)
        assertNear(Rect(712f, 152f, 1296f, 481f), picture(0, 20))
    }

    @Test
    fun `OK opens the card that shows the focus, even before it has it`() {
        show(listOf(row("a", 40)))
        tv.compose.mainClock.autoAdvance = false
        tv.press(Key.DirectionRight, times = 10)
        tv.press(Key.DirectionCenter)
        tv.compose.mainClock.autoAdvance = true

        tv.compose.runOnIdle { assertEquals(listOf("a 10"), opened.map { it.id }) }
    }

    @Test
    fun `the same title and the same video twice keep their own places`() {
        val twice = listOf(row("Snow and more", 5), row("Snow and more", 5))
        show(twice)
        tv.press(Key.DirectionRight, times = 2)
        tv.press(Key.DirectionDown)
        assertFocused(1, 0)

        tv.compose.runOnIdle { rows = listOf(twice[0], twice[1].copy(videos = twice[1].videos + twice[0].videos)) }
        assertFocused(1, 0)
        tv.press(Key.DirectionUp)
        assertFocused(0, 2)
    }

    /** As rows prepared ahead do: they come on screen in the middle of a move, just as something else is told to move. */
    @Test
    fun `cards that come on screen take nothing from what moves`() {
        var shown by mutableStateOf(false)
        var moved by mutableFloatStateOf(0f)
        tv.show {
            state = rememberRowsState()
            CathodeTheme {
                Layout({
                    Box(Modifier.size(1.dp).graphicsLayer { translationY = moved; scaleX = 1f - moved / 100f })
                    VideoRows(rows, state, onOpen = {}, onNearEnd = {}, takesFocus = false)
                }) { (moving, page), room ->
                    val placed = listOf(moving.measure(Constraints()), page.measure(room))
                    layout(room.maxWidth, room.maxHeight) {
                        placed[0].place(0, 0)
                        if (shown) {
                            moved = 50f
                            placed[1].place(0, 0)
                        }
                    }
                }
            }
        }
        tv.compose.mainClock.autoAdvance = false
        tv.compose.runOnUiThread { state.move(cardsRight = 1) }
        tv.compose.mainClock.advanceTimeBy(100)

        shown = true
        tv.compose.mainClock.autoAdvance = true

        assertNear(Rect(176f, 152f, 672f, 431f), picture(0, 0))
        assertNear(Rect(712f, 152f, 1296f, 481f), picture(0, 1))
        assertNear(Rect(176f, 841f, 672f, 1120f), picture(1, 0))
    }

    @Test
    fun `a step is drawn again only by the cards it changes`() {
        val drawn = mutableSetOf<Pair<Int, Int>>()
        val cards = (0..1).flatMap { row -> (0..5).map { row to it } }
        rows = listOf(row("a", 6), row("b", 6))
        tv.show {
            CathodeTheme {
                state = rememberRowsState()
                VideoRows(rows, state, onOpen = {}, onNearEnd = {})
                cards.forEach { (row, card) ->
                    Box(Modifier.size(1.dp).graphicsLayer { translationX = state.focusOf(row, card) + state.asideOf(row, card); drawn += row to card })
                }
            }
        }
        tv.compose.waitForIdle()
        drawn.clear()

        tv.press(Key.DirectionRight)
        tv.compose.waitForIdle()

        assertEquals(setOf(0 to 0, 0 to 1, 0 to 2), drawn) // The third as the spring runs a little past its end.
    }

    @Test
    fun `what arrives after the focus moves nothing`() {
        show(listOf(row("a", 5)))
        tv.press(Key.DirectionRight, times = 4)
        val before = picture(0, 4)

        tv.compose.runOnIdle { rows = listOf(row("a", 20), row("b", 5), row("c", 5)) }

        assertFocused(0, 4)
        assertEquals(before, picture(0, 4))
        tv.press(Key.DirectionRight)
        assertFocused(0, 5)
        assertEquals(712f, picture(0, 5).left, 1f)
    }

    @Test
    fun `a row says when its end is near, and again after a page that added too few`() {
        show(listOf(row("a", 10), row("b", 10)))
        tv.press(Key.DirectionRight, times = 4)
        tv.compose.runOnIdle { assertEquals(emptyList(), nearEnds.toList()) }

        tv.press(Key.DirectionRight)
        tv.compose.runOnIdle { assertEquals(listOf(0), nearEnds.toList()) }

        tv.compose.runOnIdle { rows = listOf(row("a", 11), rows[1]) }
        tv.compose.runOnIdle { assertEquals(listOf(0), nearEnds.toList()) }

        tv.press(Key.DirectionRight)
        tv.compose.runOnIdle { rows = listOf(row("a", 11), rows[1]) }
        tv.compose.runOnIdle { assertEquals(listOf(0, 0), nearEnds.toList()) }
    }

    @Test
    fun `Right on the last card asks again, should more have failed to come`() {
        show(listOf(row("a", 3)))
        tv.press(Key.DirectionRight, times = 2)
        val asked = tv.compose.runOnIdle { nearEnds.size }

        tv.press(Key.DirectionRight)

        tv.compose.runOnIdle { assertEquals(asked + 1, nearEnds.size) }
    }

    @Test
    fun `a held Right asks once`() {
        show(listOf(row("a", 3)))
        tv.press(Key.DirectionRight, times = 2)
        val asked = tv.compose.runOnIdle { nearEnds.size }

        tv.hold(Key.DirectionRight, ms = 3_000)

        tv.compose.runOnIdle { assertEquals(asked + 1, nearEnds.size) }
    }

    @Test
    fun `back to the start goes to the first card of the first row`() {
        show(List(8) { row("row $it", 10) })
        tv.press(Key.DirectionDown, times = 6)
        tv.press(Key.DirectionRight, times = 5)
        assertFocused(6, 5)
        tv.compose.runOnIdle {
            assertEquals(false, state.atStart)
            state.toStart()
        }

        assertFocused(0, 0)
        assertEquals(true, state.atStart)
        assertNear(Rect(176f, 152f, 760f, 481f), picture(0, 0))
    }

    @Test
    fun `an app that had to stop comes back on the same card`() {
        show(List(5) { row("row $it", 10) })
        tv.press(Key.DirectionDown, times = 3)
        tv.press(Key.DirectionRight, times = 5)

        tv.restore()

        assertFocused(3, 5)
        assertNear(Rect(712f, 152f, 1296f, 481f), picture(3, 5))
        tv.press(Key.DirectionUp)
        assertFocused(2, 0)
    }

    @Test
    fun `with less to show than before it comes back on the last card`() {
        show(List(5) { row("row $it", 10) })
        tv.press(Key.DirectionDown, times = 4)
        tv.press(Key.DirectionRight, times = 5)
        rows = List(2) { row("row $it", 3) }

        tv.restore()

        assertFocused(1, 0)
        assertEquals(152f, picture(1, 0).top, 1f)
    }
}
