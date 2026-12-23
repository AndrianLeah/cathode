package io.github.andrianleah.cathode.feature.player

import androidx.compose.runtime.BroadcastFrameClock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals

/** How far something is read, by steps of 120 px. */
@OptIn(ExperimentalCoroutinesApi::class)
class ReadingTest {
    private val clock = BroadcastFrameClock()
    private lateinit var reading: Reading

    private fun test(body: TestScope.() -> Unit) = runTest {
        reading = Reading(step = 120f, backgroundScope + clock)
        body()
    }

    private var time = 0L

    private fun TestScope.settle() = repeat(120) {
        clock.sendFrame(time)
        time += 16_000_000
        runCurrent()
    }

    @Test
    fun `it goes down by steps to its end, and back to its top`() = test {
        reading.measured(content = 1_000, room = 700)
        assertEquals(300f, reading.end)

        assertEquals(listOf(true, true, true, false), List(4) { reading.step(down = true) })
        settle()
        assertEquals(300f, reading.offset, 0.5f)

        assertEquals(listOf(true, true, true, false), List(4) { reading.step(down = false) })
        settle()
        assertEquals(0f, reading.offset, 0.5f)
    }

    @Test
    fun `what fits does not move`() = test {
        reading.measured(content = 700, room = 700)
        assertEquals(0f, reading.end)
        assertEquals(false, reading.step(down = true))
        assertEquals(false, reading.step(down = false))
    }

    @Test
    fun `steps add up while it moves`() = test {
        reading.measured(content = 5_000, room = 700)
        reading.step(down = true)
        repeat(3) { clock.sendFrame(time).also { time += 16_000_000 }; runCurrent() }
        assertEquals(true, reading.offset in 0f..119f)
        reading.step(down = true)
        settle()
        assertEquals(240f, reading.offset, 0.5f)
    }

    @Test
    fun `when it gets shorter it is not past its end`() = test {
        reading.measured(content = 5_000, room = 700)
        repeat(5) { reading.step(down = true) }
        settle()

        reading.measured(content = 900, room = 700)
        settle()

        assertEquals(200f, reading.offset, 0.5f)
        assertEquals(false, reading.step(down = true))
    }
}
