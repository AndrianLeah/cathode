package io.github.andrianleah.cathode.core.feed

import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.ui.unit.Density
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

    private fun strip(active: Int, count: Int) = Strip(active, count, videoSizes(Space.pageStart), DRAWINGS)

    private fun Strip.go(card: Int) = moveTo(card, scope, DRAWINGS) { showFocus(1f) }

    private fun frame() {
        time += FRAME_NS
        clock.sendFrame(time)
    }

    private fun Strip.lookOf(card: Int): CardLook = look(card) { 1f }

    /** Where the first of its cards begin, from the row's own start. */
    private fun Strip.lefts(): List<Float> = with(DRAWINGS) {
        List(5) { it * cardStep(sizes) - scroll(this) + sizes.growth.toPx() * lookOf(it).aside }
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

    private val halfAStep = 268f

    /** A row of five on the card at [from], [frames] after it was sent to the one [to]. */
    private fun moving(from: Int, to: Int, frames: Int) = strip(from, count = 5).apply {
        if (to != from) go(to)
        repeat(frames) { frame() }
    }

    @Test
    fun `a row that grows moves nothing, whether it rests or moves, nor does the step after it jump`() {
        val moments = listOf(Triple(4, 4, 0), Triple(3, 3, 0)) + (1..25).map { Triple(3, 4, it) } + (1..25).map { Triple(4, 3, it) }
        for ((from, to, frames) in moments) for (next in listOf(to + 1, to - 1)) {
            val row = moving(from, to, frames)
            val before = row.lefts()
            row.grow(15)
            assertSame(before, row.lefts(), "$from to $to, after $frames frames")

            row.go(next)
            val furthest = row.furthestInAFrame()
            assertTrue(furthest < halfAStep, "$from to $to, after $frames frames, then to $next: $furthest")
            assertSame(strip(next, count = 15).lefts(), row.lefts())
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
            assertSame(before, row.lefts())
        }
        row.go(6)
        assertTrue(row.furthestInAFrame() < halfAStep)
        assertSame(strip(6, count = 15).lefts(), row.lefts())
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
