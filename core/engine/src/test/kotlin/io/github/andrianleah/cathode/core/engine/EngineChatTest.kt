package io.github.andrianleah.cathode.core.engine

import com.liskovsoft.mediaserviceinterfaces.data.ChatItem
import io.github.andrianleah.cathode.core.model.ChatMessage
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class EngineChatTest {
    /** Each question as its key and when it was asked; the answers come from [answers], one each, and then nobody writes. */
    private val asked = mutableListOf<Pair<String, Long>>()
    private val answers = ArrayDeque<() -> ChatLot>()
    private val said = mutableListOf<ChatMessage>()

    private fun answer(vararg items: ChatItem, next: String? = "next", waitMs: Int? = 1_000) {
        answers += { ChatLot(items.toList(), next, waitMs) }
    }

    private fun item(id: String?, text: String? = "Text of $id", author: String? = "Tide Table", picture: String? = "picture"): ChatItem =
        fake("getId" to id, "getMessage" to text, "getAuthorName" to author, "getAuthorPhoto" to picture)

    private fun TestScope.chat() = EngineChat(
        { key ->
            asked += key to currentTime
            object : ChatRequest {
                override fun answer() = answers.removeFirstOrNull()?.invoke() ?: ChatLot(emptyList(), "quiet", 60_000)
                override fun cancel() = Unit
            }
        },
        StandardTestDispatcher(testScheduler),
    ).of("key")

    private fun TestScope.listen() = backgroundScope.launch { chat().collect(said::add) }.also { runCurrent() }

    @Test
    fun `it is asked for only by who listens, and says each message`() = runTest {
        answer(item("a", "high water in ten minutes"), item("b", author = null, picture = " "))
        chat()
        runCurrent()
        assertEquals(emptyList(), asked)

        listen()

        assertEquals(listOf("key" to 0L), asked)
        assertEquals(listOf(ChatMessage("a", "Tide Table", "picture", "high water in ten minutes"), ChatMessage("b", "", null, "Text of b")), said)
    }

    @Test
    fun `it goes on from each answer, as soon as that allows`() = runTest {
        answer(item("a"), next = "second", waitMs = 1_500)
        answer(item("b"), next = "third", waitMs = 300)
        listen()

        advanceTimeBy(2_000)

        assertEquals(listOf("key" to 0L, "second" to 1_500L, "third" to 1_800L), asked)
        assertEquals(listOf("a", "b"), said.map { it.id })
    }

    @Test
    fun `an answer that does not say how to go on, or when, is waited after, and it starts again`() = runTest {
        answer(item("a"), next = null, waitMs = 0)
        answer(item("a"), item("b"), next = "second", waitMs = null)
        listen()

        advanceTimeBy(10_001)

        assertEquals(listOf("key" to 0L, "key" to 5_000L, "second" to 10_000L), asked)
        assertEquals(listOf("a", "b"), said.map { it.id })
    }

    @Test
    fun `no answer, and it starts again after a while, and what was said is in no log`() = runTest {
        answer(item("a"), next = "second")
        repeat(3) { answers += { throw IOException("Text of a") } }
        answer(item("b"))
        listen()

        advanceTimeBy(16_001)

        assertEquals(listOf("key" to 0L, "second" to 1_000L, "key" to 6_000L, "key" to 11_000L, "key" to 16_000L), asked)
        assertEquals(listOf("a", "b"), said.map { it.id })
        assertTrue(ShadowLog.getLogs().none { "Text of" in it.msg.orEmpty() || "Tide Table" in it.msg.orEmpty() }, "What people write is in the log")
    }

    @Test
    fun `what is no message, or comes again, is left out`() = runTest {
        answer(item(null, null, null, null), item("a"), item("b", ""), item("c", " "), item("d", null), item("a", "again"), item("e"))
        listen()

        assertEquals(listOf("Text of a", "Text of e"), said.map { it.text })
    }

    @Test
    fun `who is named after a website is left out`() = runTest {
        val sites = listOf("Look.COM", "look . xyz", "look. XYZ", "Look\u2804\u0425YZ", "look.\u0441\u043Em", "look. com")
        val people = listOf("Com and go", "Dr. Comfort", "xyz", "St. Xyla")
        answer(*(sites + people).map { item(it, author = it) }.toTypedArray())
        listen()

        assertEquals(people, said.map { it.author })
    }

    @Test
    fun `who reads slowly holds nothing up, and of too many the oldest go`() = runTest {
        val read = CompletableDeferred<Unit>()
        answer(*Array(3_000) { item("$it") })
        answer(*Array(2_000) { item("${3_000 + it}") })
        backgroundScope.launch {
            chat().collect {
                said += it
                read.await()
            }
        }

        advanceTimeBy(2_500)
        assertEquals(3, asked.size)
        read.complete(Unit)
        runCurrent()

        assertEquals("4999", said.last().id)
        assertTrue(said.size < 1_000, "${said.size} were kept")
    }

    @Test
    fun `nobody listens any more, and nothing is asked for`() = runTest {
        repeat(9) { answer(item("$it")) }
        val listening = listen()

        listening.cancelAndJoin()
        advanceTimeBy(60_000)

        assertEquals(1, asked.size)
    }
}
