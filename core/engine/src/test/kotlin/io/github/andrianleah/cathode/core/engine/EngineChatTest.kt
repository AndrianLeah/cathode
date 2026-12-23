package io.github.andrianleah.cathode.core.engine

import com.liskovsoft.mediaserviceinterfaces.LiveChatService
import com.liskovsoft.mediaserviceinterfaces.data.ChatItem
import io.github.andrianleah.cathode.core.model.ChatMessage
import io.reactivex.Observable
import io.reactivex.subjects.PublishSubject
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog
import java.io.IOException
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class EngineChatTest {
    private val engine = PublishSubject.create<ChatItem>()
    private val asked = mutableListOf<String>()
    private val service = object : LiveChatService {
        override fun openLiveChatObserve(chatKey: String): Observable<ChatItem> = engine.also { asked += chatKey }
    }
    private val chat = EngineChat({ service }, Dispatchers.Unconfined).of("key")
    private val said = mutableListOf<ChatMessage>()

    private fun item(id: String?, text: String? = "Text of $id", author: String? = "Tide Table", picture: String? = "picture"): ChatItem =
        fake("getId" to id, "getMessage" to text, "getAuthorName" to author, "getAuthorPhoto" to picture)

    private fun test(body: suspend TestScope.() -> Unit) = runTest(UnconfinedTestDispatcher()) { body() }

    private fun TestScope.listen() = backgroundScope.launch { chat.collect(said::add) }

    @Test
    fun `it is asked for only by who listens, and says each message as it comes`() = test {
        assertEquals(emptyList(), asked)
        listen()
        assertEquals(listOf("key"), asked)

        engine.onNext(item("a", "high water in ten minutes"))
        assertEquals(listOf(ChatMessage("a", "Tide Table", "picture", "high water in ten minutes")), said)
        engine.onNext(item("b", author = null, picture = " "))
        assertEquals(ChatMessage("b", "", null, "Text of b"), said.last())
    }

    @Test
    fun `what is no message, or comes again, is left out`() = test {
        listen()

        listOf(item(null, null, null, null), item("a"), item("b", ""), item("c", " "), item("d", null), item("a", "again"), item("e"))
            .forEach(engine::onNext)

        assertEquals(listOf("Text of a", "Text of e"), said.map { it.text })
    }

    @Test
    fun `who is named after a website is left out`() = test {
        listen()

        listOf("Look.COM", "look . xyz", "look. XYZ", "Look\u2804\u0425YZ", "look.\u0441\u043Em", "look. com").forEachIndexed { i, author -> engine.onNext(item("$i", author = author)) }
        listOf("Com and go", "Dr. Comfort", "xyz", "St. Xyla").forEach { engine.onNext(item(it, author = it)) }

        assertEquals(listOf("Com and go", "Dr. Comfort", "xyz", "St. Xyla"), said.map { it.author })
    }

    @Test
    fun `the engine never waits for who listens, and of too many the oldest go`() = test {
        val read = CompletableDeferred<Unit>()
        backgroundScope.launch {
            chat.collect {
                said += it
                read.await()
            }
        }
        // The engine speaks on the main thread: were it held here, the app would stand still.
        val speaking = thread { repeat(5_000) { engine.onNext(item("$it")) } }
        speaking.join(10_000)
        assertFalse(speaking.isAlive, "The engine waits")

        read.complete(Unit)

        assertEquals("4999", said.last().id)
        assertTrue(said.size < 1_000, "${said.size} were kept")
    }

    @Test
    fun `nobody listens any more, and the engine is let go`() = test {
        val listening = listen()
        assertTrue(engine.hasObservers())

        listening.cancelAndJoin()

        assertFalse(engine.hasObservers())
    }

    @Test
    fun `it ends quietly when the engine fails, and what was said is in no log`() = test {
        val listening = listen()
        engine.onNext(item("a"))

        engine.onError(IOException("Text of a"))

        assertTrue(listening.isCompleted)
        assertTrue(ShadowLog.getLogs().none { "Text of" in it.msg.orEmpty() || "Tide Table" in it.msg.orEmpty() }, "What people write is in the log")
    }
}
