package io.github.andrianleah.cathode.core.feed

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import io.github.andrianleah.cathode.core.designsystem.component.CardSize
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.model.Badge
import io.github.andrianleah.cathode.core.model.Video
import io.github.andrianleah.cathode.core.model.VideoRow
import io.github.andrianleah.cathode.core.testing.Samples
import io.github.andrianleah.cathode.core.testing.TvRule
import io.github.andrianleah.cathode.core.testing.assertNear
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowTrace

@RunWith(RobolectricTestRunner::class)
class VideoRowsTest {
    @get:Rule val tv = TvRule()

    private var rows by mutableStateOf(Samples.home)
    private lateinit var state: RowsState
    private val opened = mutableListOf<Video>()
    private val nearEnds = mutableStateListOf<Int>()

    /** The keys the rows had no use for. */
    private val passed = mutableListOf<Key>()
    private var resting by mutableStateOf(true)
    private var size by mutableStateOf(CardSize.Default)

    private fun video(id: String, watched: Float? = null) =
        Video(id, "Video $id", "Channel", "1K views", Badge.Text("1:00"), watched, null)

    private fun row(title: String, count: Int, from: Int = 0) =
        VideoRow(title, List(count) { video("$title ${it + from}") })

    private fun show(rows: List<VideoRow> = this.rows, size: CardSize = CardSize.Default) {
        this.rows = rows
        this.size = size
        tv.show {
            CathodeTheme {
                state = rememberRowsState()
                VideoRows(this.rows, state, onOpen = { opened += it }, onNearEnd = { nearEnds += it }, size = this.size)
            }
        }
    }

    /** The rows as the player has them, on a page with a button of its own that has the focus while they rest. */
    private fun showResting(rows: List<VideoRow>, takesFocus: Boolean = true) {
        this.rows = rows
        tv.show {
            CathodeTheme {
                state = rememberRowsState()
                Box(Modifier.onKeyEvent { event -> event.type == KeyEventType.KeyDown && passed.add(event.key) }) {
                    val button = remember { FocusRequester() }
                    Box(Modifier.testTag("button").size(1.dp).focusRequester(button).focusable())
                    LaunchedEffect(resting) { if (resting) button.requestFocus() }
                    VideoRows(
                        this@VideoRowsTest.rows, state, onOpen = { opened += it }, onNearEnd = { nearEnds += it },
                        Modifier.padding(top = 200.dp - Space.pageTop), takesFocus, start = Space.playerSide, resting = resting,
                    )
                }
            }
        }
    }

    /** How tall the first row's title is drawn on that page; null when it does not show. */
    private fun titleHeight(): Float? = runCatching { tv.drawn(Rect(96f, 400f, 400f, 480f)) { it.red > 0.4f }.height }.getOrNull()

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
    fun `a row without a title begins with its cards, and the next one is as far as ever`() {
        show(listOf(row("", 4), row("b", 4)))

        assertEquals(48f, picture(0, 0).top, 1f)
        assertEquals(813f - 104f, picture(1, 0).top, 1f)
    }

    @Test
    fun `how far the first row has gone is told, for what stands over it`() {
        show(listOf(row("a", 4), row("b", 4)))
        assertEquals(0f, tv.compose.runOnIdle { state.scrolledAway() }, 1f)

        tv.press(Key.DirectionDown)

        assertEquals(661f, tv.compose.runOnIdle { state.scrolledAway() }, 1f)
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
            tv.compose.onAllNodes(isFocused(), useUnmergedTree = true).assertCountEquals(1)
        }
        tv.compose.mainClock.autoAdvance = true

        assertFocused(0, 20)
        assertNear(Rect(712f, 152f, 1296f, 481f), picture(0, 20))
    }

    @Test
    fun `a held Down goes through some ten rows a second, and a held Right past every card`() {
        show(List(40) { row("r$it", 40) })
        tv.hold(Key.DirectionDown, 1_500) // Repeated every 50 ms, from half a second on.
        tv.compose.waitForIdle()
        assertEquals(1 + 11, state.activeRow)

        tv.hold(Key.DirectionRight, 1_500)
        tv.compose.waitForIdle()
        assertEquals(1 + 21, state.activeCard(state.activeRow))
    }

    @Test
    fun `while Down is held the cards it runs past only grow, and the focus waits for where it stops`() {
        show(List(40) { row("r$it", 3) })
        fun largeWords() = tv.placed(hasTestTag("with the focus")).size
        assertEquals(1, largeWords())

        tv.compose.mainClock.autoAdvance = false
        tv.compose.onRoot().performKeyInput {
            keyDown(Key.DirectionDown)
            advanceEventTime(900)
        }
        repeat(6) {
            tv.compose.mainClock.advanceTimeByFrame()
            assertEquals(0, largeWords())
        }
        assertTrue(state.activeRow > 3)
        tv.compose.onNodeWithTag(card(1, 0), useUnmergedTree = true).assertIsFocused()

        tv.compose.onRoot().performKeyInput { keyUp(Key.DirectionDown) }
        tv.compose.mainClock.autoAdvance = true
        tv.compose.waitForIdle()
        assertFocused(state.activeRow, 0)
        assertEquals(1, largeWords())
    }

    /** The cards that are made, on the screen or ready to come on it. */
    private fun made(rows: Int, cards: Int) = (0 until rows).flatMap { row -> (0 until cards).map { row to it } }.filter { (row, card) ->
        tv.compose.onAllNodes(hasTestTag(card(row, card)), useUnmergedTree = true)
            .fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
    }

    @Test
    fun `the rows made ready below stay ready, as a step settles and as the next one starts`() {
        tv.makeAhead()
        show(List(12) { row("r$it", 6) })
        tv.compose.waitForIdle()
        tv.compose.mainClock.autoAdvance = false
        repeat(3) {
            val below = made(rows = 8, cards = 6).filter { (row) -> row > state.activeRow }
            assertTrue(below.size >= 12, "$below")
            tv.press(Key.DirectionDown)
            repeat(40) {
                assertEquals(emptyList<Pair<Int, Int>>(), below - made(rows = 8, cards = 6).toSet())
                tv.compose.mainClock.advanceTimeByFrame()
            }
        }
    }

    @Test
    fun `a row's cards come one with each frame, that with the focus first`() {
        fun there() = made(rows = 1, cards = 6).map { (_, card) -> card }
        tv.compose.mainClock.autoAdvance = false
        show(listOf(row("a", 40)))
        assertEquals(listOf(0), there())

        val coming = List(6) { tv.compose.mainClock.advanceTimeByFrame().run { there().size } }
        assertTrue((listOf(1) + coming).zipWithNext().all { (before, after) -> after - before in 0..1 }, "$coming")
        assertEquals(listOf(0, 1, 2, 3), there())
    }

    @Test
    fun `the cards of all rows, too, come one with each frame`() {
        tv.compose.mainClock.autoAdvance = false
        show(List(3) { row("r$it", 40) })

        val coming = List(16) { made(rows = 3, cards = 6).size.also { tv.compose.mainClock.advanceTimeByFrame() } }
        assertTrue(coming.zipWithNext().all { (before, after) -> after - before in 0..1 }, "$coming")
        assertEquals(4 * coming.first(), coming.last(), "$coming")
    }

    @Test
    fun `the cards of a row still to come are laid out as they are made, not all as it shows`() {
        tv.makeAhead()
        show(List(12) { row("r$it", 6) })
        tv.compose.waitForIdle()
        val widths = (0..3).map { tv.compose.onNodeWithTag(card(2, it), useUnmergedTree = true).fetchSemanticsNode().size.width }
        assertEquals(List(4) { 496 }, widths)
    }

    @Test
    fun `a service that reads the screen finds the two rows on it, not those that are ready around them`() {
        tv.makeAhead()
        show(List(12) { row("r$it", 6) })
        fun toRead() = (0..11).filter { tv.compose.onAllNodes(hasTestTag(card(it, 0))).fetchSemanticsNodes(false).isNotEmpty() }
        assertEquals(listOf(0, 1), toRead())

        tv.press(Key.DirectionDown, times = 3)
        assertEquals(listOf(3, 4), toRead())
        assertTrue(made(rows = 12, cards = 1).size >= 5)
    }

    /** The rows whose active card a service hears of. */
    private fun heard() = rows.indices.filter { row ->
        tv.compose.onAllNodes(hasTestTag(card(row, state.activeCard(row)))).fetchSemanticsNodes(false).isNotEmpty()
    }

    /** Whether it hears of the row you are on at each of 20 frames after a press of [key], and then once all is still. */
    private fun heardAfter(key: Key): Pair<List<Boolean>, Boolean> {
        fun hears() = state.activeRow in heard()
        tv.compose.mainClock.autoAdvance = false
        tv.press(key)
        val moving = List(20) { tv.compose.mainClock.advanceTimeByFrame().let { hears() } }
        tv.compose.mainClock.autoAdvance = true
        tv.compose.waitForIdle()
        return moving to hears()
    }

    @Test
    fun `while the page or a row moves a service that reads the screen hears of nothing on it, and then of all`() {
        tv.turnOnService()
        show(List(12) { row("r$it", 12) })
        listOf(Key.DirectionDown, Key.DirectionRight, Key.DirectionUp).forEach { key ->
            assertEquals(List(20) { false } to true, heardAfter(key), "$key")
        }
    }

    @Test
    fun `nor does it between one step and the next, while the first still goes on`() {
        tv.turnOnService()
        show(List(12) { row("r$it", 12) })
        tv.compose.mainClock.autoAdvance = false
        listOf(Key.DirectionDown, Key.DirectionDown, Key.DirectionRight, Key.DirectionUp, Key.DirectionLeft).forEach { key ->
            tv.press(key)
            repeat(7) {
                tv.compose.mainClock.advanceTimeByFrame()
                assertEquals(emptyList<Int>(), heard(), "$key, frame $it")
            }
        }
    }

    @Test
    fun `one that is turned on over the page is heard of too`() {
        fun speaks(on: Boolean) = AccessibilityServiceInfo().apply {
            feedbackType = if (on) AccessibilityServiceInfo.FEEDBACK_SPOKEN else AccessibilityServiceInfo.FEEDBACK_HAPTIC
        }
        val services = shadowOf(ApplicationProvider.getApplicationContext<Context>().getSystemService(AccessibilityManager::class.java))
        val app = object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry(this).apply { currentState = Lifecycle.State.RESUMED }
        }
        rows = List(12) { row("r$it", 12) }
        tv.show {
            CathodeTheme {
                state = rememberRowsState()
                CompositionLocalProvider(LocalLifecycleOwner provides app) { VideoRows(rows, state, onOpen = {}, onNearEnd = {}) }
            }
        }
        fun hearsAll() = heardAfter(if (state.activeRow == 0) Key.DirectionDown else Key.DirectionUp).first.all { it }
        assertEquals(false, hearsAll())

        // The first service of all, which speaks.
        tv.compose.runOnIdle {
            services.setEnabledAccessibilityServiceList(listOf(speaks(true)))
            services.setEnabled(true)
        }
        assertEquals(true, hearsAll(), "the first service")

        // It goes, and one for the remote's keys stays: with that on, a reader says so only by asking for touches.
        tv.compose.runOnIdle {
            services.setEnabled(false)
            services.setEnabledAccessibilityServiceList(listOf(speaks(false)))
            services.setEnabled(true)
        }
        assertEquals(false, hearsAll(), "only the remote's")
        tv.compose.runOnIdle { services.setTouchExplorationEnabled(true) }
        assertEquals(true, hearsAll(), "by touch")
        tv.compose.runOnIdle { services.setTouchExplorationEnabled(false) }
        assertEquals(false, hearsAll(), "gone again")

        // Or, of one that does not, as the app comes back from where it was turned on.
        tv.compose.runOnIdle {
            app.lifecycle.currentState = Lifecycle.State.STARTED
            services.setEnabledAccessibilityServiceList(listOf(speaks(true)))
        }
        assertEquals(false, hearsAll(), "not known yet")
        tv.compose.runOnIdle { app.lifecycle.currentState = Lifecycle.State.RESUMED }
        assertEquals(true, hearsAll(), "back again")
    }

    @Test
    fun `a screen reader hears of the page also while it moves`() {
        tv.turnOnService(speaks = true)
        show(List(12) { row("r$it", 12) })
        listOf(Key.DirectionDown, Key.DirectionRight, Key.DirectionUp).forEach { key ->
            assertEquals(List(20) { true } to true, heardAfter(key), "$key")
        }
    }

    @Test
    fun `while the page or a row scrolls Compose does not go through it at every frame for a service that reads the screen`() {
        tv.turnOnService()
        tv.makeAhead()
        show(List(12) { row("r$it", 12) })
        tv.press(Key.DirectionRight, times = 2)
        tv.compose.waitForIdle()
        tv.compose.mainClock.autoAdvance = false
        listOf(Key.DirectionDown, Key.DirectionUp, Key.DirectionRight).forEach { key ->
            tv.press(key)
            val times = List(40) { tv.timesReadInFrame() }
            assertTrue(times.sum() <= 7, "$key: $times") // Some ten times a second it does whatever the page does.
        }
    }

    @Test
    fun `what a held Down runs past has no more than shows, and is not read, until the key is up`() {
        tv.makeAhead()
        show(List(40) { row("r$it", 6) })
        fun cards(row: Int) = (0..5).filter { tv.compose.onAllNodes(hasTestTag(card(row, it)), true).fetchSemanticsNodes(false).isNotEmpty() }
        fun read() = (0..5).filter { tv.compose.onAllNodes(hasTestTag(card(state.activeRow, it))).fetchSemanticsNodes(false).isNotEmpty() }
        tv.compose.waitForIdle()
        assertEquals((0..5).toList() to (0..5).toList(), cards(0) to read())

        tv.compose.mainClock.autoAdvance = false
        tv.compose.onRoot().performKeyInput {
            keyDown(Key.DirectionDown)
            advanceEventTime(1_200)
        }
        repeat(6) {
            tv.compose.mainClock.advanceTimeByFrame()
            assertEquals(emptyList<Int>() to emptyList<Int>(), cards(state.activeRow).filter { it > 3 } to read())
        }

        tv.compose.onRoot().performKeyInput { keyUp(Key.DirectionDown) }
        tv.compose.mainClock.autoAdvance = true
        tv.compose.waitForIdle()
        assertEquals((0..5).toList() to (0..5).toList(), cards(state.activeRow) to read())
    }

    @Test
    fun `what a held Right runs past only grows too, and the focus waits for where it stops`() {
        show(listOf(row("a", 40)))
        fun largeWords() = tv.placed(hasTestTag("with the focus")).size
        tv.compose.mainClock.autoAdvance = false
        tv.compose.onRoot().performKeyInput {
            keyDown(Key.DirectionRight)
            advanceEventTime(1_200)
        }
        repeat(6) {
            tv.compose.mainClock.advanceTimeByFrame()
            assertEquals(0, largeWords())
        }
        assertTrue(state.activeCard(0) > 8)
        tv.compose.onNodeWithTag(card(0, 1), useUnmergedTree = true).assertIsFocused()

        tv.compose.onRoot().performKeyInput { keyUp(Key.DirectionRight) }
        tv.compose.mainClock.autoAdvance = true
        tv.compose.waitForIdle()
        assertFocused(0, state.activeCard(0))
        assertEquals(1, largeWords())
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

        tv.compose.runOnIdle { rows = listOf(twice[0], twice[1].copy(cards = twice[1].cards + twice[0].cards)) }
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
                    Box(Modifier.size(1.dp).graphicsLayer { translationX = state.look(row, card).run { focus + aside }; drawn += row to card })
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

    /** Where the pictures of the first row begin that the page has, by their places. */
    private fun lefts() = (0..14).filter { tv.placed(hasTestTag(card(0, it))).isNotEmpty() }.associateWith { picture(0, it).left }

    private fun furthest(before: Map<Int, Float>, after: Map<Int, Float>) =
        before.keys.intersect(after.keys).maxOf { abs(after.getValue(it) - before.getValue(it)) }

    /**
     * Lets a row of five grow on its card at [from], or half way from there to the next, and then goes on: [down] or to the
     * [right]. No key is pressed, since for the length of one a test goes through several frames at once.
     */
    private fun assertGrowsWithoutAJump(from: Int, onTheWay: Boolean, down: Int, right: Int, atMost: Float) {
        val what = "from $from${if (onTheWay) " and a half" else ""}, then $down down and $right right"
        tv.compose.runOnIdle { rows = listOf(row("a", 5), row("b", 5)) }
        tv.compose.runOnIdle { state.toStart() }
        tv.press(Key.DirectionRight, times = from)
        tv.compose.waitForIdle()
        tv.compose.mainClock.autoAdvance = false
        if (onTheWay) {
            tv.compose.runOnUiThread { state.move(cardsRight = 1) }
            while (state.look(0, from).focus > 0.5f) tv.compose.mainClock.advanceTimeByFrame()
        }

        var last = lefts()
        fun assertAFrameMoves(atMost: Float) {
            tv.compose.mainClock.advanceTimeByFrame()
            val now = lefts()
            assertTrue(furthest(last, now) < atMost, "$what: ${furthest(last, now)}")
            last = now
        }
        tv.compose.runOnUiThread { rows = listOf(row("a", 15), row("b", 5)) }
        repeat(2) { assertAFrameMoves(if (onTheWay) atMost / 2 else 1f) } // By the second one the page has heard of it.
        assertTrue(tv.compose.runOnUiThread { state.move(down, right) }, what)
        repeat(50) { assertAFrameMoves(atMost) }
        tv.compose.mainClock.autoAdvance = true
    }

    @Test
    fun `a row that grows while you are at its end does not jump, wherever you go next`() {
        show(listOf(row("a", 5), row("b", 5)))
        for ((cards, halfAStep) in listOf(CardSize.Default to 268f, CardSize.Compact to 210f)) {
            tv.compose.runOnIdle { size = cards }
            for ((down, right) in listOf(0 to 1, 0 to -1, 1 to 0)) {
                assertGrowsWithoutAJump(from = 4, onTheWay = false, down, right, atMost = halfAStep)
                assertGrowsWithoutAJump(from = 3, onTheWay = false, down, right, atMost = halfAStep)
                assertGrowsWithoutAJump(from = 3, onTheWay = true, down, right, atMost = halfAStep)
            }
        }
    }

    /** Where the pictures of the first row begin and end, across. */
    private fun assertAcross(vararg sides: Pair<Float, Float>) = sides.forEachIndexed { card, (left, right) ->
        val at = picture(0, card)
        assertEquals(left, at.left, 1f, "$card")
        assertEquals(right, at.right, 1f, "$card")
    }

    /** Two rows of Compact cards, the first with some of its videos watched. */
    private fun showCompact(count: Int = 6) =
        show(listOf(VideoRow("a", List(count) { video("a $it", watched = 0.5f) }), row("b", count)), CardSize.Compact)

    @Test
    fun `Compact cards stand as drawn, and the two beside the one with the focus give it their width`() {
        showCompact()
        assertAcross(176f to 636f, 676f to 1016f, 1056f to 1396f, 1436f to 1816f, 1856f to 2236f)

        tv.press(Key.DirectionRight)

        assertFocused(0, 1)
        assertAcross(176f to 516f, 556f to 1016f, 1056f to 1396f, 1436f to 1816f, 1856f to 2236f)
        assertNear(Rect(556f, 152f, 1016f, 411f), picture(0, 1))
        assertNear(Rect(176f, 152f, 516f, 343f), picture(0, 0))
        repeat(5) { assertNear(Rect(176f + it * 420f, 747f, 556f + it * 420f, 961f), picture(1, it)) }
    }

    @Test
    fun `a Compact row ends at the same margin, the focus in its fourth place`() {
        showCompact()
        tv.press(Key.DirectionRight, times = 2)
        assertEquals(556f, picture(0, 2).left, 1f)

        tv.press(Key.DirectionRight, times = 3)

        assertFocused(0, 5)
        assertNear(Rect(1364f, 152f, 1824f, 411f), picture(0, 5))
        assertEquals(listOf(340f, 340f), listOf(3, 4).map { picture(0, it).width })
    }

    @Test
    fun `Compact cards come one with each frame too, the five that show`() {
        fun there() = made(rows = 1, cards = 7).map { (_, card) -> card }
        tv.compose.mainClock.autoAdvance = false
        show(listOf(row("a", 40)), CardSize.Compact)
        assertEquals(listOf(0), there())

        val coming = List(8) { tv.compose.mainClock.advanceTimeByFrame().run { there().size } }
        assertTrue((listOf(1) + coming).zipWithNext().all { (before, after) -> after - before in 0..1 }, "$coming")
        assertEquals(listOf(0, 1, 2, 3, 4), there())
    }

    @Test
    fun `a Compact row asks for more one card earlier, since it shows one more`() {
        show(listOf(row("a", 10)), CardSize.Compact)
        tv.press(Key.DirectionRight, times = 3)
        tv.compose.runOnIdle { assertEquals(emptyList(), nearEnds.toList()) }

        tv.press(Key.DirectionRight)
        tv.compose.runOnIdle { assertEquals(listOf(0), nearEnds.toList()) }
    }

    /** How wide the words at rest are laid out in the cards that are there. */
    private fun wordsWidths(): Set<Int> =
        tv.placed(hasTestTag("title") and hasAnyAncestor(hasTestTag("at rest"))).map { it.size.width }.toSet()

    @Test
    fun `the words of Compact cards are all as narrow as beside the one with the focus, whatever moves`() {
        show(List(40) { row("r$it", 40) }, CardSize.Compact)
        assertEquals(setOf(340), wordsWidths())

        tv.compose.mainClock.autoAdvance = false
        for (key in listOf(Key.DirectionRight, Key.DirectionLeft, Key.DirectionDown, Key.DirectionUp)) {
            tv.compose.onRoot().performKeyInput {
                keyDown(key)
                advanceEventTime(900)
            }
            assertTrue(state.key.runs)
            repeat(6) {
                assertEquals(setOf(340), wordsWidths())
                tv.compose.mainClock.advanceTimeByFrame()
            }
            tv.compose.onRoot().performKeyInput { keyUp(key) }
            repeat(20) {
                assertEquals(setOf(340), wordsWidths())
                tv.compose.mainClock.advanceTimeByFrame()
            }
        }
    }

    @Test
    fun `cards of another size stand in the same places, with the focus where it was`() {
        show(List(5) { row("row $it", 10) })
        tv.press(Key.DirectionDown, times = 3)
        tv.press(Key.DirectionRight, times = 5)

        tv.compose.runOnIdle { size = CardSize.Compact }

        assertFocused(3, 5)
        assertNear(Rect(556f, 152f, 1016f, 411f), picture(3, 5))
        assertEquals(152f + 567f, picture(4, 0).top, 1f)
        assertEquals(1, tv.placed(hasTestTag("with the focus")).size)

        tv.compose.runOnIdle { size = CardSize.Default }
        assertFocused(3, 5)
        assertNear(Rect(712f, 152f, 1296f, 481f), picture(3, 5))
        tv.press(Key.DirectionUp)
        assertFocused(2, 0)
    }

    @Test
    fun `a step along Compact cards is drawn again only by those it changes`() {
        val drawn = mutableSetOf<Int>()
        rows = listOf(row("a", 9))
        tv.show {
            CathodeTheme {
                state = rememberRowsState()
                VideoRows(rows, state, onOpen = {}, onNearEnd = {}, size = CardSize.Compact)
                repeat(9) { card ->
                    Box(Modifier.size(1.dp).graphicsLayer { translationX = state.look(0, card).run { focus + squeeze + aside }; drawn += card })
                }
            }
        }
        tv.press(Key.DirectionRight, times = 3)
        tv.compose.waitForIdle()
        drawn.clear()

        tv.press(Key.DirectionRight)
        tv.compose.waitForIdle()

        assertEquals(setOf(2, 3, 4, 5, 6), drawn) // The last as the spring runs a little past its end.
    }

    /** How many texts Compose measures during [moving]. */
    private fun textsMeasured(moving: () -> Unit): Int {
        fun soFar() = ShadowTrace.getPreviousSections().count { it.startsWith("Text") && it.endsWith(":measure") }
        tv.compose.waitForIdle()
        val before = soFar()
        moving()
        tv.compose.waitForIdle()
        return soFar() - before
    }

    @Test
    fun `along a Compact row nothing is measured but the larger words of the card that gets the focus`() {
        show(listOf(row("a", 9)), CardSize.Compact)
        assertEquals(3, textsMeasured { tv.press(Key.DirectionRight) })
        assertEquals(3, textsMeasured { tv.press(Key.DirectionLeft) })
    }

    @Test
    fun `nor from one Compact row to the next`() {
        show(List(3) { row("r$it", 9) }, CardSize.Compact)
        tv.press(Key.DirectionDown) // The first time the next row is made, a card with each frame.
        tv.press(Key.DirectionUp)

        assertEquals(3, textsMeasured { tv.press(Key.DirectionDown) })
        assertEquals(3, textsMeasured { tv.press(Key.DirectionUp) })
    }

    @Test
    fun `cards of another size, and then of the first again, keep the focus as it moves on`() {
        tv.makeAhead()
        show(List(14) { row("r$it", 20) })
        repeat(4) { n ->
            CardSize.entries.forEach { size ->
                tv.compose.runOnIdle { this.size = size }
                tv.compose.waitForIdle()
                assertFocused(0, 0)
                tv.press(Key.DirectionDown, times = 6)
                assertFocused(6, 0)
                tv.press(Key.DirectionRight, times = 3)
                assertFocused(6, 3)
                tv.press(Key.DirectionLeft, times = 3)
                tv.press(Key.DirectionUp, times = 6)
                assertFocused(0, 0)
            }
        }
    }

    private fun cardsMade(moving: () -> Unit): Int {
        tv.compose.waitForIdle()
        return tv.composed("CardInRow") {
            moving()
            tv.compose.waitForIdle()
        }
    }

    @Test
    fun `a step makes no card again but the one that takes the focus`() {
        show(List(3) { row("r$it", 9) })
        CardSize.entries.forEach { size ->
            tv.compose.runOnIdle { this.size = size }
            tv.press(Key.DirectionDown) // The first time the next row is made.
            tv.press(Key.DirectionUp)

            // As it is to take the focus, and as it has.
            assertEquals(2, cardsMade { tv.press(Key.DirectionDown) }, "$size, down")
            assertEquals(2, cardsMade { tv.press(Key.DirectionUp) }, "$size, up")

            tv.press(Key.DirectionRight) // The first time the card at the right edge comes.
            tv.press(Key.DirectionLeft)
            assertEquals(2, cardsMade { tv.press(Key.DirectionRight) }, "$size, right")
            assertEquals(2, cardsMade { tv.press(Key.DirectionLeft) }, "$size, left")
        }
    }

    @Test
    fun `nor does a key held down, as it starts to run and as it is let go`() {
        show(List(3) { row("r$it", 9) })
        tv.press(Key.DirectionDown, times = 2)
        tv.press(Key.DirectionUp, times = 2)

        tv.compose.mainClock.autoAdvance = false
        val running = cardsMade {
            tv.compose.onRoot().performKeyInput {
                keyDown(Key.DirectionDown)
                advanceEventTime(600)
            }
        }
        val stopping = cardsMade {
            tv.compose.onRoot().performKeyInput { keyUp(Key.DirectionDown) }
            tv.compose.mainClock.autoAdvance = true
        }

        assertEquals(2, state.activeRow)
        // The first press is a step like any other: its card takes the focus.
        assertEquals(2 to 2, running to stopping)
    }

    @Test
    fun `the rows a held key ran past get ready one with each frame, once it is let go`() {
        tv.makeAhead()
        show(List(40) { row("r$it", 9) })
        tv.compose.waitForIdle()
        tv.compose.mainClock.autoAdvance = false
        tv.compose.onRoot().performKeyInput {
            keyDown(Key.DirectionDown)
            advanceEventTime(1_200)
        }
        repeat(6) { tv.compose.mainClock.advanceTimeByFrame() }

        tv.compose.onRoot().performKeyInput { keyUp(Key.DirectionDown) }
        val lists = List(12) { tv.composed("StripRow") { tv.compose.mainClock.advanceTimeByFrame() } }

        assertTrue(lists.sum() >= 4 && lists.all { it <= 1 }, "$lists")
    }

    @Test
    fun `Up on the first row is for the page around`() {
        showResting(listOf(row("a", 4), row("b", 4)))
        tv.compose.runOnIdle { resting = false }

        tv.press(Key.DirectionDown)
        tv.press(Key.DirectionUp)
        assertFocused(0, 0)
        assertEquals(emptyList(), passed)

        tv.press(Key.DirectionUp)

        assertFocused(0, 0)
        assertEquals(listOf(Key.DirectionUp), passed)
    }

    @Test
    fun `rows that rest stand where they are told, all alike, and take no focus`() {
        showResting(listOf(row("a", 5)))

        listOf(96f, 632f, 1168f, 1704f).forEachIndexed { card, x ->
            assertNear(Rect(x, 504f, x + 496f, 783f), picture(0, card))
        }
        assertEquals(null, titleHeight()) // It would stand over what the page has there.
        tv.compose.onNodeWithTag("button").assertIsFocused()
        // However it is asked for.
        tv.press(Key.DirectionDown)
        tv.press(Key.DirectionRight)
        tv.compose.onNodeWithTag("button").assertIsFocused()
        tv.compose.runOnIdle { state.requestFocus() }
        tv.compose.onNodeWithTag("button").assertIsFocused()
        tv.compose.runOnIdle { assertEquals(emptyList(), nearEnds.toList()) }
    }

    @Test
    fun `rows that wake take the focus, and the card you were on grows in its place`() {
        showResting(listOf(row("a", 5)))
        tv.compose.runOnIdle { resting = false }

        assertFocused(0, 0)
        assertNear(Rect(96f, 504f, 680f, 833f), picture(0, 0))
        assertEquals(720f, picture(0, 1).left, 1f)
        assertEquals(36f, titleHeight()!!, 4f) // The large one.

        tv.press(Key.DirectionRight, times = 4)
        assertFocused(0, 4)
        assertEquals(1824f, picture(0, 4).right, 1f)

        tv.compose.runOnIdle { resting = true }
        assertEquals(496f, picture(0, 4).width, 1f)
        tv.compose.onNodeWithTag("button").assertIsFocused()

        tv.compose.runOnIdle { resting = false }
        assertFocused(0, 4)
        assertEquals(1824f, picture(0, 4).right, 1f)
    }

    @Test
    fun `rows that came while the focus was elsewhere leave it there, and take it as they wake`() {
        resting = false
        showResting(listOf(row("a", 5)), takesFocus = false)
        assertFalse(tv.compose.runOnIdle { state.hasFocus })

        tv.compose.runOnIdle { resting = true }
        tv.compose.onNodeWithTag("button").assertIsFocused()
        tv.compose.runOnIdle { resting = false }
        assertFocused(0, 0)
    }

    @Test
    fun `half way awake a card is half grown`() {
        showResting(listOf(row("a", 5)))
        tv.compose.mainClock.autoAdvance = false
        tv.compose.runOnUiThread { resting = false }
        val widths = List(20) {
            tv.compose.mainClock.advanceTimeByFrame()
            picture(0, 0).width
        }

        assertTrue(widths.any { it in 510f..570f }, "$widths")
        assertEquals(584f, widths.max(), 1f)
    }

    @Test
    fun `videos that come while the rows rest take no focus`() {
        showResting(listOf(row("a", 5)))

        tv.compose.runOnIdle { rows = listOf(row("a", 9), row("b", 4)) }
        tv.compose.runOnIdle { rows = listOf(row("c", 3)) }

        tv.compose.onNodeWithTag("button").assertIsFocused()
        assertEquals(496f, picture(0, 0).width, 1f)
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
    fun `rows a held key runs past ask for nothing, the one it stops on does`() {
        show(List(20) { row("row $it", 3) })
        tv.press(Key.DirectionDown)
        tv.compose.runOnIdle { nearEnds.clear() }

        tv.hold(Key.DirectionDown, ms = 2_000)

        // The first step is that of a press, which cannot know that more will come.
        tv.compose.runOnIdle {
            assertTrue(state.activeRow > 4, "on row ${state.activeRow}")
            assertEquals(listOf(2, state.activeRow), nearEnds.toList())
        }
    }

    @Test
    fun `a held Right asks on its way, so that the row does not end under it`() {
        show(List(20) { row("row $it", 30) })
        tv.hold(Key.DirectionDown, ms = 2_000)
        val row = tv.compose.runOnIdle { state.activeRow }

        tv.compose.mainClock.autoAdvance = false
        tv.compose.onRoot().performKeyInput {
            keyDown(Key.DirectionRight)
            advanceEventTime(1_750)
        }
        repeat(2) { tv.compose.mainClock.advanceTimeByFrame() }
        assertTrue(state.activeCard(row) in 25..28, "on card ${state.activeCard(row)}")
        assertEquals(setOf(row), nearEnds.toSet())

        tv.compose.onRoot().performKeyInput { keyUp(Key.DirectionRight) }
        tv.compose.mainClock.autoAdvance = true
    }

    @Test
    fun `a step along a row does not make the page again to count what is left`() {
        show(listOf(row("a", 10)))
        tv.compose.waitForIdle()
        val made = List(5) {
            tv.composed("VideoRows") {
                tv.press(Key.DirectionRight)
                tv.compose.waitForIdle()
            }
        }

        assertEquals(List(5) { 0 }, made)
        tv.compose.runOnIdle { assertEquals(listOf(0), nearEnds.toList()) }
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
    fun `sent back to the start while they rest, the rows take no focus`() {
        showResting(listOf(row("a", 5)))
        tv.compose.runOnIdle { resting = false }
        tv.press(Key.DirectionRight, times = 2)
        assertFocused(0, 2)
        tv.compose.runOnIdle { resting = true }
        tv.compose.runOnIdle { state.toStart() }

        tv.compose.onNodeWithTag("button").assertIsFocused()
        tv.compose.runOnIdle { resting = false }
        assertFocused(0, 0)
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
