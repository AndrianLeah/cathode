package io.github.andrianleah.cathode.feature.player

import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.ui.unit.Density
import io.github.andrianleah.cathode.core.model.Comment
import io.github.andrianleah.cathode.core.model.Page
import io.github.andrianleah.cathode.core.model.Pages
import io.github.andrianleah.cathode.core.model.Replies
import io.github.andrianleah.cathode.core.testing.PlayerSamples
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Where the comments stand as you go through them, in px of a pane 872 tall. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class CommentsStateTest {
    private val clock = BroadcastFrameClock()
    private var time = 0L
    private val density = Density(2f)
    private val setter = CommentSetter(measurer(density), density, "Replies")

    private fun comment(id: Int, lines: Int = 1, replies: Replies? = null) =
        Comment("$id", "Somebody $id", null, "a day ago", List(lines) { "Line $it" }.joinToString("\n"), "", replies)

    private fun page(vararg comments: Comment, next: Pages<Comment>? = null) = Pages { Page(comments.toList(), next) }

    private fun test(comments: Pages<Comment>, body: TestScope.(CommentsState) -> Unit) = runTest {
        val state = CommentsState(comments, setter, backgroundScope + clock, StandardTestDispatcher(testScheduler))
        state.list.room = 872f
        state.list.open()
        runCurrent()
        body(state)
        state.close()
    }

    private fun TestScope.frame() {
        clock.sendFrame(time)
        time += 16_000_000
        runCurrent()
    }

    private fun TestScope.settle() = repeat(150) { frame() }

    private fun TestScope.step(state: CommentsState, down: Boolean, times: Int = 1) {
        repeat(times) { state.list.step(down) }
        settle()
    }

    private fun CommentsState.top(index: Int) = list.top(index)

    /**
     * One of a line has 80 px of name, 12 and 44 of text with the focus, 4 and 40 at rest; 24 are between two. Android gives
     * the larger text a pixel more than its lines have.
     */
    private val tall = 80f + 12 + 45 + 24
    private val short = 80f + 4 + 40 + 24

    @Test
    fun `the one you are on is at the top, larger, and the others go on under it`() = test(page(*Array(10) { comment(it) })) { state ->
        assertEquals(listOf(0f, tall, tall + short, tall + 2 * short), List(4) { state.top(it) })
        assertEquals("0", state.list.on?.id)

        step(state, down = true)
        assertEquals("1", state.list.on?.id)
        assertEquals(listOf(-tall, 0f, tall, tall + short), List(4) { state.top(it) }.map { Math.round(it).toFloat() })

        step(state, down = false)
        assertEquals(listOf(0f, tall, tall + short), List(3) { state.top(it) }.map { Math.round(it).toFloat() })
        step(state, down = false)
        assertEquals("0", state.list.on?.id)
    }

    @Test
    fun `nothing jumps on the way to the next, or to one far away`() = test(page(*Array(30) { comment(it, lines = 1 + it % 5) })) { state ->
        for (steps in listOf(1, 1, 7, -3, -5, 12)) {
            repeat(kotlin.math.abs(steps)) { state.list.step(down = steps > 0) }
            var before = List(30) { state.top(it) }
            repeat(150) {
                frame()
                val now = List(30) { state.top(it) }
                // All move by about as much, give or take what one of them grows meanwhile.
                val moved = now.zip(before) { a, b -> a - b }
                assertTrue(moved.max() - moved.min() < 200, "$steps: $moved")
                assertTrue(now.zipWithNext().all { (a, b) -> b - a >= short - 1 }, "$steps: $now")
                before = now
            }
            assertEquals(0f, state.top(state.list.current), 0.6f)
        }
    }

    @Test
    fun `the last one can be at the top too, and Down stays there`() = test(page(comment(0), comment(1))) { state ->
        step(state, down = true, times = 5)
        assertEquals("1", state.list.on?.id)
        assertEquals(0f, state.top(1), 0.6f)
    }

    @Test
    fun `one taller than the pane is read to its end first, and from below its end comes first`() =
        test(page(comment(0), comment(1, lines = 30), comment(2))) { state ->
            val end = 872f - 160 - (80 + 12 + 30 * 44 + 1) // Clear of the fade over what follows.
            step(state, down = true)
            step(state, down = true)
            assertEquals("1", state.list.on?.id)
            assertEquals(-132f, state.top(1), 0.6f)

            step(state, down = true, times = 5)
            assertEquals("1", state.list.on?.id)
            assertEquals(end, state.top(1), 0.6f)
            step(state, down = true)
            assertEquals("2", state.list.on?.id)

            step(state, down = false)
            assertEquals("1", state.list.on?.id)
            assertEquals(end, state.top(1), 0.6f)
            step(state, down = false, times = 6)
            assertEquals(0f, state.top(1), 0.6f)
            step(state, down = false)
            assertEquals("0", state.list.on?.id)
        }

    @Test
    fun `at its end the last one has only the margin under it`() = test(page(comment(0, lines = 30))) { state ->
        step(state, down = true, times = 20)
        assertEquals(872f - 48 - (80 + 12 + 30 * 44 + 1), state.top(0), 0.6f)
        assertEquals(-48f, state.list.after(), 0.6f)
    }

    @Test
    fun `the next page is asked for five before the end, and Down goes on once it is there`() {
        val gate = CompletableDeferred<Unit>()
        var asked = 0
        val next = Pages { asked++; gate.await(); Page(listOf(comment(20)), null) }
        test(page(*Array(20) { comment(it) }, next = next)) { state ->
            step(state, down = true, times = 13)
            assertEquals(0, asked)
            step(state, down = true)
            assertEquals(1, asked)
            step(state, down = true, times = 10)
            assertEquals("19", state.list.on?.id)

            gate.complete(Unit)
            settle()
            assertEquals("19", state.list.on?.id)
            step(state, down = true)
            assertEquals("20", state.list.on?.id)
            assertEquals(1, asked)
        }
    }

    @Test
    fun `replies stand under the comment they are to, which cannot have the focus, and Back returns to it`() {
        val replies = Replies("2 replies", page(comment(10), comment(11), comment(12)))
        test(page(comment(0), comment(1, lines = 5, replies = replies), comment(2))) { state ->
            assertEquals(false, state.openReplies())
            step(state, down = true)
            assertEquals(true, state.openReplies())
            state.list.room = 872f
            settle()

            assertEquals("1", state.thread?.id)
            assertEquals("10", state.list.on?.id)
            val over = 80f + 4 + 3 * 40 + 24
            assertEquals(listOf(0f, over, over + tall), List(3) { state.top(it) })
            assertEquals(false, state.openReplies())
            step(state, down = false)
            assertEquals("10", state.list.on?.id)

            step(state, down = true)
            assertEquals("11", state.list.on?.id)
            assertEquals(0f, state.top(2), 0.6f)
            step(state, down = false)
            assertEquals(over, state.top(1), 0.6f)

            assertEquals(true, state.back())
            assertEquals(null, state.thread)
            assertEquals("1", state.list.on?.id)
            assertEquals(false, state.back())
        }
    }

    @Test
    fun `replies that come once you have gone back open nothing`() {
        val gate = CompletableDeferred<Unit>()
        test(page(comment(0, replies = Replies("", Pages { gate.await(); Page(listOf(comment(5)), null) })))) { state ->
            state.openReplies()
            runCurrent()
            val replies = state.list
            assertEquals(false, replies.isThere)
            state.back()

            gate.complete(Unit)
            settle()

            assertEquals(false, replies.isThere)
            assertEquals("0", state.list.on?.id)
        }
    }

    @Test
    fun `only those that show are there, and one more either way`() = test(page(*Array(20) { comment(it) })) { state ->
        assertEquals(0..6, state.list.shown)
        step(state, down = true, times = 8)
        assertEquals(7..14, state.list.shown)
    }

    @Test
    fun `each comment is laid out once`() {
        val comments = Array(20) { comment(it) }
        test(page(*comments)) { state ->
            val laid = List(20) { state.list[it] }
            step(state, down = true, times = 19)
            step(state, down = false, times = 19)
            state.list.open()
            settle()
            assertEquals(laid, List(20) { state.list[it] })
            assertNotEquals(laid[0].rest, laid[0].focused)
        }
    }

    @Test
    fun `the drawings' first comment is as tall as drawn`() = test(page(*PlayerSamples.comments.toTypedArray())) { state ->
        assertEquals(listOf(0f, 305f, 533f, 681f), List(4) { state.top(it) })
    }
}
