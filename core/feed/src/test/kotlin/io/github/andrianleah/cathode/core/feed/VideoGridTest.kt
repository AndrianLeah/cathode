package io.github.andrianleah.cathode.core.feed

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.unit.dp
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.model.Badge
import io.github.andrianleah.cathode.core.model.Video
import io.github.andrianleah.cathode.core.model.VideoRow
import io.github.andrianleah.cathode.core.testing.TvRule
import io.github.andrianleah.cathode.core.testing.assertNear
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The places are those of drawings 9 and 10, in their px. */
@RunWith(RobolectricTestRunner::class)
class VideoGridTest {
    @get:Rule val tv = TvRule()

    private var sections by mutableStateOf(emptyList<VideoRow>())
    private lateinit var state: GridState
    private val elsewhere = FocusRequester()
    private val opened = mutableListOf<String>()
    private var nearEnds = 0
    private var laidOut = 0

    /** The keys the grid had no use for. */
    private val passed = mutableListOf<Key>()

    private fun videos(ids: IntRange, watched: Float? = null) =
        ids.map { Video("$it", "Video $it", "Channel", "1K views", Badge.Text("1:00"), watched, null) }

    private fun section(ids: IntRange, title: String = "", watched: Float? = null) = VideoRow(title, videos(ids, watched))

    private fun show(vararg sections: VideoRow, takesFocus: Boolean = true) {
        this.sections = sections.toList()
        tv.show {
            CathodeTheme {
                state = rememberGridState()
                Box(Modifier.onKeyEvent { event -> event.type == KeyEventType.KeyDown && passed.add(event.key) }) {
                    Box(Modifier.testTag("elsewhere").size(1.dp).focusRequester(elsewhere).focusable())
                    LaunchedEffect(Unit) { if (!takesFocus) elsewhere.requestFocus() }
                    VideoGrid(
                        this@VideoGridTest.sections, state, onOpen = { opened += it.id }, onNearEnd = { nearEnds++ },
                        Modifier.padding(start = gridStart).layout { grid, constraints ->
                            laidOut++
                            val placed = grid.measure(constraints)
                            layout(placed.width, placed.height) { placed.place(0, 0) }
                        },
                        takesFocus,
                    )
                }
            }
        }
    }

    private fun picture(line: Int, column: Int) = tv.bounds("picture", inside = "card $line $column")

    private fun assertFocused(line: Int, column: Int) {
        tv.compose.onNodeWithTag("card $line $column").assertIsFocused()
    }

    /** Where the pictures of [line] begin and end, across. */
    private fun assertAcross(line: Int, vararg sides: Pair<Float, Float>) = sides.forEachIndexed { column, (left, right) ->
        val at = picture(line, column)
        assertEquals(left, at.left, 1f, "$line $column")
        assertEquals(right, at.right, 1f, "$line $column")
    }

    /** The lines whose words are laid out for a card beside the one with the focus. */
    private fun narrowLines() = (0..9).filter { line ->
        tv.placed(hasTestTag("title") and hasAnyAncestor(hasTestTag("card $line 2"))).any { it.size.width == 340 }
    }

    private fun largeWords() = tv.placed(hasTestTag("with the focus")).size

    @Test
    fun `while a key is held the lines it runs through only grow, and where it stops the words change`() {
        show(section(1..90))
        assertEquals(listOf(0) to 1, narrowLines() to largeWords())

        tv.compose.mainClock.autoAdvance = false
        tv.compose.onRoot().performKeyInput {
            keyDown(Key.DirectionDown)
            advanceEventTime(700)
        }
        repeat(6) {
            tv.compose.mainClock.advanceTimeByFrame()
            assertTrue(state.key.runs)
            assertEquals(emptyList<Int>() to 0, narrowLines() to largeWords())
        }

        tv.compose.onRoot().performKeyInput { keyUp(Key.DirectionDown) }
        tv.compose.mainClock.autoAdvance = true
        tv.compose.waitForIdle()
        assertEquals(listOf(state.activeLine) to 1, narrowLines() to largeWords())
    }

    @Test
    fun `while the grid moves a service that reads the screen hears of nothing in it, and then of all`() {
        tv.turnOnService()
        show(section(1..90))
        fun hears() = tv.compose.onAllNodes(hasTestTag("card ${state.activeLine} 0")).fetchSemanticsNodes(false).isNotEmpty()
        listOf(Key.DirectionDown, Key.DirectionRight, Key.DirectionUp).forEach { key ->
            tv.compose.mainClock.autoAdvance = false
            tv.press(key)
            assertEquals(List(20) { false }, List(20) { tv.compose.mainClock.advanceTimeByFrame().let { hears() } }, "$key")
            tv.compose.mainClock.autoAdvance = true
            tv.compose.waitForIdle()
            assertTrue(hears(), "$key")
        }
    }

    @Test
    fun `while a key is held Android's focus waits, and goes to where it stops`() {
        show(section(1..90))
        tv.compose.mainClock.autoAdvance = false
        tv.compose.onRoot().performKeyInput {
            keyDown(Key.DirectionDown)
            advanceEventTime(900)
        }
        repeat(6) { tv.compose.mainClock.advanceTimeByFrame() }
        assertTrue(state.activeLine > 3)
        tv.compose.onNodeWithTag("card 1 0", useUnmergedTree = true).assertIsFocused()
        // Nor is what it runs past read to anybody.
        tv.compose.onNodeWithTag("card ${state.activeLine} 0").assertDoesNotExist()

        tv.compose.onRoot().performKeyInput { keyUp(Key.DirectionDown) }
        tv.compose.mainClock.autoAdvance = true
        tv.compose.onNodeWithTag("card ${state.activeLine} 0").assertIsFocused()
    }

    @Test
    fun `a held key goes through some ten lines a second, and no faster than they can be made`() {
        show(section(1..90))
        tv.hold(Key.DirectionDown, 1_500) // Repeated every 50 ms, from half a second on.
        tv.compose.waitForIdle()
        assertEquals(1 + 11, state.activeLine)
    }

    @Test
    fun `as it first shows its lines come one with each frame, that with the focus first`() {
        fun there() = (0..9).filter { tv.placed(hasTestTag("card $it 0")).isNotEmpty() }
        tv.compose.mainClock.autoAdvance = false
        show(section(1..90))
        assertEquals(listOf(0), there())

        val coming = List(6) { tv.compose.mainClock.advanceTimeByFrame().run { there().size } }
        assertEquals(coming.sorted(), coming)
        assertTrue((listOf(1) + coming).zipWithNext().all { (before, after) -> after - before <= 1 }, "$coming")
        assertEquals(listOf(0, 1, 2), there())
    }

    @Test
    fun `a key held on at the last line, or whose end is never heard, runs no more`() {
        show(section(1..9))
        tv.compose.onRoot().performKeyInput {
            keyDown(Key.DirectionDown)
            advanceEventTime(2_000)
        }
        tv.compose.waitForIdle()
        assertEquals(2, state.activeLine)
        assertFalse(state.key.runs)
        assertEquals(listOf(2) to 1, narrowLines() to largeWords())
    }

    @Test
    fun `without the focus three stand in each line, all alike`() {
        show(section(0..8), takesFocus = false)

        assertNear(Rect(600f, 48f, 980f, 262f), picture(0, 0))
        repeat(2) { assertAcross(it, 600f to 980f, 1020f to 1400f, 1440f to 1820f) }
        assertEquals(listOf(48f, 482f, 916f), (0..2).map { picture(it, 0).top })
        tv.compose.onNodeWithTag("elsewhere").assertIsFocused()
    }

    @Test
    fun `the one with the focus grows, and the two beside it give it the room`() {
        show(section(0..8))
        assertFocused(0, 0)
        assertAcross(0, 600f to 1060f, 1100f to 1440f, 1480f to 1820f)

        tv.press(Key.DirectionRight)
        assertFocused(0, 1)
        assertAcross(0, 600f to 940f, 980f to 1440f, 1480f to 1820f)
        assertNear(Rect(980f, 48f, 1440f, 307f), picture(0, 1))
        assertAcross(1, 600f to 980f, 1020f to 1400f, 1440f to 1820f)

        tv.press(Key.DirectionRight)
        assertFocused(0, 2)
        assertAcross(0, 600f to 940f, 980f to 1320f, 1360f to 1820f)
    }

    @Test
    fun `far down a list of thousands, a step tells no more cards how they look than at its start`() {
        show(section(0..4_999))
        repeat(40) { tv.press(Key.DirectionDown) }
        assertFocused(40, 0)
        assertTrue(state.cardLooks.size <= 30, "${state.cardLooks.size} cards are told")
    }

    @Test
    fun `the line of a video among thousands is found in a few looks`() {
        var looks = 0
        val lines = gridLines(listOf(section(0..4_999)))
        val counted = object : AbstractList<GridLine>() {
            override val size get() = lines.size
            override fun get(index: Int) = lines[index].also { looks++ }
        }

        assertEquals(listOf(0, 0, 1, 1_000, 1_666), listOf(0, 2, 3, 3_002, 4_999).map { counted.lineOf(it) })
        assertTrue(looks < 100, "$looks looks")
        assertEquals(0, emptyList<GridLine>().lineOf(0))
    }

    @Test
    fun `the lines under it make room, more so for a wave, and a title stands before its section`() {
        show(section(0..2), section(3..8, "Your last visit, 2 days ago"))
        tv.press(Key.DirectionRight)
        assertEquals(607f, picture(1, 0).top, 1f)
        assertEquals(1041f, picture(2, 0).top, 1f)
        val title = tv.drawn(Rect(600f, 500f, 1400f, 600f)) { it.red > 0.4f }
        assertNear(Rect(600f, 538f, 1130f, 577f), title, 4f)
    }

    @Test
    fun `under a watched one the next line is lower by the wave`() {
        show(section(0..5, watched = 0.5f))
        assertEquals(555f, picture(1, 0).top, 1f)
    }

    @Test
    fun `the line you are on stands at the top, under its title if it has one`() {
        show(section(0..5), section(6..11, "Your last visit"))
        tv.press(Key.DirectionDown)
        assertFocused(1, 0)
        assertEquals(48f, picture(1, 0).top, 1f)

        tv.press(Key.DirectionDown)
        assertFocused(2, 0)
        assertEquals(152f, picture(2, 0).top, 1f)
        assertEquals(631f, picture(3, 0).top, 1f)

        tv.press(Key.DirectionDown)
        assertEquals(48f, picture(3, 0).top, 1f)
        tv.press(Key.DirectionUp, times = 3)
        assertFocused(0, 0)
        assertEquals(48f, picture(0, 0).top, 1f)
    }

    @Test
    fun `Up and Down keep the column, over a line that is shorter too`() {
        show(section(0..3), section(4..9, "Later"))
        tv.press(Key.DirectionRight, times = 2)

        tv.press(Key.DirectionDown)
        assertFocused(1, 0)
        assertAcross(1, 600f to 1060f)
        tv.press(Key.DirectionDown)
        assertFocused(2, 2)
        tv.press(Key.DirectionUp, times = 2)
        assertFocused(0, 2)
    }

    @Test
    fun `what the grid has no use for is left to the page`() {
        show(section(0..5))
        tv.press(Key.DirectionLeft)
        tv.press(Key.DirectionUp)
        assertEquals(listOf(Key.DirectionLeft, Key.DirectionUp), passed)

        passed.clear()
        tv.press(Key.DirectionRight, times = 4)
        tv.press(Key.DirectionDown, times = 3)
        assertEquals(emptyList(), passed)
        assertFocused(1, 2)
    }

    @Test
    fun `OK opens the one you are on`() {
        show(section(0..8))
        tv.press(Key.DirectionDown)
        tv.press(Key.DirectionRight)
        tv.press(Key.DirectionCenter)
        assertEquals(listOf("4"), opened)
    }

    @Test
    fun `it asks for more two lines before the end, once for each length`() {
        show(section(0..14))
        tv.press(Key.DirectionDown)
        assertEquals(0, nearEnds)
        tv.press(Key.DirectionDown)
        assertEquals(1, nearEnds)
        tv.press(Key.DirectionRight)
        tv.press(Key.DirectionDown)
        assertEquals(1, nearEnds)

        tv.compose.runOnIdle { sections = listOf(section(0..15)) }
        tv.compose.waitForIdle()
        assertEquals(2, nearEnds)
    }

    @Test
    fun `Down on the last line asks again, once however long it is held`() {
        show(section(0..1))
        assertEquals(1, nearEnds)
        tv.press(Key.DirectionDown)
        assertEquals(2, nearEnds)
    }

    @Test
    fun `those that come later move nothing`() {
        show(section(0..3))
        tv.press(Key.DirectionDown)
        val before = picture(1, 0)

        tv.compose.runOnIdle { sections = listOf(section(0..9)) }

        assertFocused(1, 0)
        assertEquals(before, picture(1, 0))
        assertAcross(1, 600f to 1060f, 1100f to 1440f, 1480f to 1820f)
    }

    @Test
    fun `nothing is laid out while the focus goes along a line`() {
        tv.compose.mainClock.autoAdvance = false
        show(section(0..29))
        tv.compose.mainClock.advanceTimeBy(1_000)
        listOf(Key.DirectionRight, Key.DirectionRight, Key.DirectionLeft).forEach { key ->
            tv.press(key)
            tv.compose.mainClock.advanceTimeBy(50) // The list hears once which card has the focus.
            val before = laidOut
            tv.compose.mainClock.advanceTimeBy(1_000)
            assertEquals(before, laidOut)
        }
    }

    @Test
    fun `when the focus leaves all are alike again, and it comes back to the one it left`() {
        show(section(0..8))
        tv.press(Key.DirectionDown)
        tv.press(Key.DirectionRight)

        tv.compose.runOnIdle { elsewhere.requestFocus() }
        tv.compose.waitForIdle()
        assertAcross(1, 600f to 980f, 1020f to 1400f, 1440f to 1820f)
        assertEquals(48f, picture(1, 0).top, 1f)

        tv.compose.runOnIdle { state.requestFocus() }
        tv.compose.waitForIdle()
        assertFocused(1, 1)
        assertAcross(1, 600f to 940f, 980f to 1440f, 1480f to 1820f)
    }

    @Test
    fun `the place is kept when the app has to stop`() {
        show(section(0..14))
        tv.press(Key.DirectionDown, times = 2)
        tv.press(Key.DirectionRight)
        tv.restore()
        assertFocused(2, 1)
        assertEquals(48f, picture(2, 1).top, 1f)
    }

    @Test
    fun `a card on a line of its own keeps its words clear of the next title`() {
        show(section(0..0), section(1..3, "Your last visit"))
        tv.compose.onNodeWithText("Your last visit").assertExists()
        assertEquals(607f, picture(1, 0).top, 1f)
    }
}
