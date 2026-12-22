package io.github.andrianleah.cathode.feature.player

import io.github.andrianleah.cathode.core.model.Phase
import io.github.andrianleah.cathode.core.model.Progress
import io.github.andrianleah.cathode.core.testing.FakePlayer
import io.github.andrianleah.cathode.core.testing.PlayerSamples
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SeekStateTest {
    private val test = TestScope()
    private val player = FakePlayer(progress = Progress(positionMs = 60_000, durationMs = 1_810_000))
    private val ends = mutableListOf<String>()
    private val seek = SeekState(player, test.backgroundScope, onSent = { ends += "sent" }, onDropped = { ends += "dropped" })

    private fun later(ms: Long) {
        test.advanceTimeBy(ms)
        test.runCurrent()
    }

    @Test
    fun `a step aims ten seconds on, and the video jumps once you stop`() {
        assertTrue(seek.step(forward = true, heldMs = 0))
        assertEquals(70_000, seek.targetMs)
        later(599)
        assertEquals(emptyList(), player.calls)

        later(1)

        assertEquals(listOf("seekTo 70000"), player.calls)
        assertNull(seek.targetMs)
        assertEquals(listOf("sent"), ends)
    }

    @Test
    fun `three quick steps are one jump`() {
        repeat(3) {
            seek.step(forward = true, heldMs = 0)
            later(300)
        }
        later(1_000)

        assertEquals(listOf("seekTo 90000"), player.calls)
    }

    @Test
    fun `steps go back too, and undo each other`() {
        seek.step(forward = false, heldMs = 0)
        assertEquals(50_000, seek.targetMs)
        seek.step(forward = true, heldMs = 0)
        assertEquals(60_000, seek.targetMs)
    }

    @Test
    fun `OK sends it at once, and only then`() {
        seek.step(forward = true, heldMs = 0)
        seek.confirm()
        assertEquals(listOf("seekTo 70000"), player.calls)
        assertNull(seek.targetMs)
        later(1_000)

        assertEquals(1, player.calls.size)
        assertEquals(emptyList(), ends) // Who confirms knows.
    }

    @Test
    fun `with nothing aimed at there is nothing to send`() {
        seek.confirm()
        assertEquals(emptyList(), player.calls)
    }

    @Test
    fun `going back sends nothing`() {
        seek.step(forward = true, heldMs = 0)
        seek.cancel()
        assertNull(seek.targetMs)
        later(1_000)

        assertEquals(emptyList(), player.calls)
        assertEquals(emptyList(), ends)
    }

    @Test
    fun `held, the steps grow by half every second, and the video jumps once`() {
        player.progress.value = Progress(positionMs = 0, durationMs = 36_000_000)
        val steps = (0L..5_000L step 50).map { held ->
            val before = seek.targetMs ?: 0
            seek.step(forward = true, heldMs = held)
            later(50)
            seek.targetMs!! - before
        }
        assertEquals(listOf(10_000L, 15_000L, 22_500L, 33_750L, 50_625L, 75_937L), steps.distinct())
        assertEquals(emptyList(), player.calls)
        val aimed = seek.targetMs

        later(600)

        assertEquals(listOf("seekTo $aimed"), player.calls)
    }

    @Test
    fun `it never aims past the ends`() {
        repeat(300) { seek.step(forward = true, heldMs = 10_000) }
        assertEquals(1_810_000, seek.targetMs)
        repeat(300) { seek.step(forward = false, heldMs = 10_000) }
        assertEquals(0, seek.targetMs)
    }

    @Test
    fun `before the length is known nothing happens`() {
        player.progress.value = Progress()

        assertFalse(seek.step(forward = true, heldMs = 0))
        assertNull(seek.targetMs)
        later(1_000)
        assertEquals(emptyList(), player.calls)
    }

    @Test
    fun `the video changes while you aim, and nothing is sent to the next one`() {
        later(0)
        seek.step(forward = true, heldMs = 0)
        player.state.update { it.copy(video = null) }
        player.state.update { it.copy(video = PlayerSamples.upNext.videos[0]) }
        later(0)
        assertNull(seek.targetMs)
        assertEquals(listOf("dropped"), ends)
        later(1_000)

        assertEquals(emptyList(), player.calls)
    }

    @Test
    fun `even OK sends nothing to the next one`() {
        later(0)
        seek.step(forward = true, heldMs = 0)
        player.state.update { it.copy(video = PlayerSamples.upNext.videos[0]) }

        seek.confirm()

        assertEquals(emptyList(), player.calls)
    }

    @Test
    fun `whatever else changes the aim stays`() {
        later(0)
        seek.step(forward = true, heldMs = 0)
        player.state.update { it.copy(phase = Phase.Loading, segments = PlayerSamples.segments) }
        later(600)

        assertEquals(listOf("seekTo 70000"), player.calls)
        assertEquals(listOf("sent"), ends)
    }
}
