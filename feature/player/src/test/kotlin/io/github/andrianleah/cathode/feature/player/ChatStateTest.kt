package io.github.andrianleah.cathode.feature.player

import androidx.compose.ui.unit.Density
import io.github.andrianleah.cathode.core.model.ChatMessage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertSame

/** When the messages of a live chat show, and which. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ChatStateTest {
    private val density = Density(2f)
    private val setter = ChatSetter(measurer(density), density)
    private val chat = MutableSharedFlow<ChatMessage>()

    private fun test(body: suspend TestScope.(ChatState) -> Unit) = runTest {
        val state = ChatState(chat, setter, StandardTestDispatcher(testScheduler))
        backgroundScope.launch { state.follow() }
        runCurrent()
        body(state)
    }

    private suspend fun TestScope.write(ids: IntRange) {
        ids.forEach { chat.emit(ChatMessage("$it", "Somebody", null, "Message $it")) }
        runCurrent()
    }

    private fun TestScope.wait(ms: Long) {
        advanceTimeBy(ms)
        runCurrent()
    }

    private fun ChatState.ids() = messages.map { it.message.id.toInt() }

    @Test
    fun `the last ten of the first lot show at once`() = test { state ->
        write(1..25)
        wait(100)

        assertEquals((16..25).toList(), state.ids())
    }

    @Test
    fun `those of a later lot come one by one`() = test { state ->
        write(1..3)
        wait(100)
        write(4..11)

        assertEquals((1..4).toList(), state.ids())
        for (last in 5..11) {
            wait(249)
            assertEquals(last - 1, state.ids().last())
            wait(1)
            assertEquals((1..last).toList(), state.ids())
        }
    }

    @Test
    fun `when more wait than can come, only the newest eight still do`() = test { state ->
        write(1..1)
        wait(100)
        write(2..41)
        wait(10_000)

        // The first of them went on its way before the others were there.
        assertEquals(listOf(1, 2) + (34..41), state.ids())
    }

    @Test
    fun `no more than fifty are kept`() = test { state ->
        write(1..10)
        for (id in 11..80) {
            write(id..id)
            wait(300)
        }

        assertEquals((31..80).toList(), state.ids())
    }

    @Test
    fun `one that has shown stays as it was laid out`() = test { state ->
        write(1..2)
        wait(100)
        val first = state.messages.first()
        write(3..3)
        wait(300)

        assertSame(first, state.messages.first())
        assertEquals(state.messages.sumOf { it.height + 24.0 }.toFloat(), state.written)
    }

    @Test
    fun `it is quiet after eight seconds, until somebody writes`() = test { state ->
        wait(7_999)
        assertEquals(false, state.isQuiet)
        wait(1)
        assertEquals(true, state.isQuiet)

        write(1..1)
        wait(100)
        assertEquals(false, state.isQuiet)
        assertEquals(listOf(1), state.ids())
    }

    @Test
    fun `followed again it starts from the latest, and nobody listens in between`() = runTest {
        val state = ChatState(chat, setter, StandardTestDispatcher(testScheduler))
        val first = launch { state.follow() }
        runCurrent()
        write(1..5)
        wait(100)
        first.cancelAndJoin()
        assertEquals(0, chat.subscriptionCount.value)

        backgroundScope.launch { state.follow() }
        runCurrent()
        assertEquals(1, chat.subscriptionCount.value)
        assertEquals(emptyList(), state.ids())
        write(8..9)
        wait(100)
        assertEquals(listOf(8, 9), state.ids())
    }

    @Test
    fun `a message without a name is its text alone, and none is lower than its picture`() = test { state ->
        chat.emit(ChatMessage("1", "", null, "Hello"))
        chat.emit(ChatMessage("2", "Somebody", null, "Hello"))
        wait(100)

        assertEquals(null, state.messages[0].name)
        assertEquals(48f, state.messages[0].height)
        assertEquals(72f, state.messages[1].height)
    }
}
