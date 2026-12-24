package io.github.andrianleah.cathode.core.feed

import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.ui.unit.Density
import io.github.andrianleah.cathode.core.designsystem.component.CardSize
import io.github.andrianleah.cathode.core.designsystem.token.Space
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val DRAWINGS = Density(2f)
private const val FRAME_NS = 16_666_667L

/** A row that nothing lays out, in px of the drawings, moved one frame at a time. */
@RunWith(RobolectricTestRunner::class)
class StripTest {
    private val clock = BroadcastFrameClock()
    private val scope = CoroutineScope(Dispatchers.Unconfined + clock)
    private var time = 0L

    private fun strip(active: Int, count: Int, size: CardSize = CardSize.Compact) =
        Strip(active, count, videoSizes(size, Space.pageStart), DRAWINGS)

    private fun Strip.go(card: Int) = moveTo(card, scope) { showFocus(1f) }

    private fun frame() {
        time += FRAME_NS
        clock.sendFrame(time)
    }

    private fun Strip.lookOf(card: Int): CardLook = look(card) { 1f }

    /** Where the first of its cards begin, from the row's own start. */
    private fun Strip.lefts(cards: Int = 5): List<Float> =
        with(DRAWINGS) { List(cards) { it * cardStep(sizes) - scroll() + lookOf(it).aside } }

    /** Its cards that have narrowed. */
    private fun Strip.narrow(): List<Int> = (0 until count).filter { lookOf(it).squeeze == 1f }

    /** How far each of its cards is from the next. */
    private fun Strip.gaps(): List<Float> = with(DRAWINGS) {
        val rights = lefts(count).mapIndexed { card, left ->
            left + sizes.card.toPx() + sizes.growth.toPx() * lookOf(card).focus - sizes.squeeze.toPx() * lookOf(card).squeeze
        }
        lefts(count).drop(1).zip(rights) { left, right -> left - right }
    }

    private fun assertSame(expected: List<Float>, actual: List<Float>, message: String = "the row") =
        assertTrue(expected.zip(actual).all { (one, other) -> abs(one - other) < 0.5f }, "$message: expected $expected, got $actual")

    /** The furthest that a card goes in one frame of the next second. */
    private fun Strip.furthestInAFrame(): Float {
        var before = lefts()
        return (1..60).maxOf {
            frame()
            val now = lefts()
            now.zip(before).maxOf { (one, other) -> abs(one - other) }.also { before = now }
        }
    }

    private val halfASteps = mapOf(CardSize.Default to 268f, CardSize.Compact to 210f)

    /** A row of five on the card at [from], [frames] after it was sent to the one [to]. */
    private fun moving(from: Int, to: Int, frames: Int, size: CardSize) = strip(from, count = 5, size).apply {
        if (to != from) go(to)
        repeat(frames) { frame() }
    }

    @Test
    fun `the two nearest to the one with the focus narrow, or what there is of them`() {
        assertEquals(listOf(listOf(1, 2), listOf(0, 2), listOf(1, 3), listOf(2, 4), listOf(2, 3)), List(5) { strip(it, count = 5).narrow() })
        assertEquals(listOf(listOf(1, 2), listOf(0, 2), listOf(0, 1)), List(3) { strip(it, count = 3).narrow() })
        assertEquals(listOf(listOf(1), listOf(0)), List(2) { strip(it, count = 2).narrow() })
        assertEquals(emptyList(), strip(0, count = 1).narrow())
    }

    @Test
    fun `the cards keep their distance at every moment of a step, past its end too`() {
        for (size in CardSize.entries) for (count in 1..6) for (from in 0 until count) for (to in listOf(from - 1, from + 1)) {
            if (to !in 0 until count) continue
            val row = strip(from, count, size)
            row.go(to)
            repeat(60) { frame ->
                frame()
                val gaps = row.gaps()
                assertTrue(gaps.all { abs(it - 40f) < 0.01f }, "$size, $from to $to of $count, frame $frame: $gaps")
            }
        }
    }

    @Test
    fun `where a step runs past the row's end, what is narrow stays so`() {
        val row = strip(1, count = 5)
        row.go(0)
        while (row.cursor.value > 0f) frame()
        val past = List(10) { frame(); row.cursor.value to row.narrow() }.filter { (place) -> place < 0f }
        assertTrue(past.size > 3, "$past")
        assertEquals(setOf(listOf(1, 2)), past.map { (_, narrow) -> narrow }.toSet())
    }

    @Test
    fun `cards that do not narrow move aside by all that the one with the focus grows`() {
        val row = strip(0, count = 5, CardSize.Default)
        assertEquals(listOf(0f, 88f, 88f, 88f, 88f), List(5) { row.lookOf(it).aside })
        row.go(1)
        repeat(4) { frame() }
        val place = row.cursor.value
        assertTrue(place in 0.1f..0.9f)
        assertEquals(listOf(0f, 88f * (1 - place), 88f, 88f, 88f), List(5) { row.lookOf(it).aside })
        assertEquals(List(5) { 0f }, List(5) { row.lookOf(it).squeeze })
    }

    @Test
    fun `a row without the focus stands as at rest, and with some of it part of the way`() {
        val row = strip(1, count = 5)
        val asides = List(5) { row.lookOf(it).aside }
        assertEquals(listOf(0f, -40f, 40f, 0f, 0f), asides)
        row.showFocus(0.5f)
        assertEquals(asides.map { it / 2 }, List(5) { row.lookOf(it).aside })
        assertEquals(listOf(0.5f, 0f, 0.5f, 0f, 0f), List(5) { row.lookOf(it).squeeze })
        row.showFocus(0f)
        assertEquals(List(5) { 0f }, List(5) { row.lookOf(it).run { aside + squeeze + focus } })
    }

    @Test
    fun `a row that has let the focus go works nothing out as it moves on elsewhere, until it is back`() {
        var asked = 0
        val counts = object : Density {
            override val density: Float get() = DRAWINGS.density.also { asked++ }
            override val fontScale = DRAWINGS.fontScale
        }
        val row = Strip(1, 20, videoSizes(CardSize.Compact, Space.pageStart), counts)
        fun looks() = List(20) { row.lookOf(it).run { listOf(focus, squeeze, aside) } }
        val with = looks()
        row.showFocus(0f)
        val without = looks()
        assertEquals(List(20) { listOf(0f, 0f, 0f) }, without)

        asked = 0
        repeat(10) { row.showFocus(0f) }
        assertEquals(0, asked)

        row.showFocus(1f)
        assertEquals(with, looks())
        row.showFocus(0f)
        assertEquals(without, looks())
    }

    @Test
    fun `a row that grows moves nothing, whether it rests or moves, nor does the step after it jump`() {
        val moments = listOf(Triple(4, 4, 0), Triple(3, 3, 0)) + (1..25).map { Triple(3, 4, it) } + (1..25).map { Triple(4, 3, it) }
        for ((size, halfAStep) in halfASteps) for ((from, to, frames) in moments) for (next in listOf(to + 1, to - 1)) {
            val what = "$size, $from to $to, after $frames frames"
            val row = moving(from, to, frames, size)
            val before = row.lefts()
            row.grow(15)
            row.showFocus(1f)
            assertSame(before, row.lefts(), what)
            assertTrue(row.gaps().take(4).all { abs(it - 40f) < 0.01f }, "$what: ${row.gaps()}")

            row.go(next)
            val furthest = row.furthestInAFrame()
            assertTrue(furthest < halfAStep, "$what, then to $next: $furthest")
            assertSame(strip(next, count = 15, size).lefts(), row.lefts(), what)
        }
    }

    @Test
    fun `a row that goes on growing under a move moves nothing either`() {
        val row = strip(4, count = 5)
        listOf(7, 9).forEach(row::grow)
        assertSame(strip(4, count = 5).lefts(), row.lefts())

        row.go(5)
        listOf(11, 12, 15).forEach {
            repeat(4) { frame() }
            val before = row.lefts()
            row.grow(it)
            row.showFocus(1f)
            assertSame(before, row.lefts())
        }
        row.go(6)
        assertTrue(row.furthestInAFrame() < halfASteps.getValue(CardSize.Compact))
        assertSame(strip(6, count = 15).lefts(), row.lefts())
    }

    @Test
    fun `a row that grows again before a move's first frame still gives up how it stood`() {
        val row = strip(4, count = 5)
        row.grow(10)
        row.go(5)
        row.grow(15)
        row.showFocus(1f)
        repeat(120) { frame() }
        assertSame(strip(5, count = 15).lefts(), row.lefts())
    }

    @Test
    fun `where a row grew it stays as it was, until the focus moves along it`() {
        val row = strip(4, count = 5)
        row.grow(15)
        row.showFocus(0f)
        row.showFocus(1f)
        assertSame(strip(4, count = 5).lefts(), row.lefts())
    }
}
