package io.github.andrianleah.cathode.core.engine

import androidx.test.core.app.ApplicationProvider
import com.liskovsoft.sharedutils.prefs.GlobalPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okio.Buffer
import org.junit.After
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val CHAT = "get_live_chat"

/** What the live chat really asks for, and of a server on this computer that takes its time. */
@RunWith(RobolectricTestRunner::class)
class EngineChatDoorTest {
    // As EngineSetup does: the engine's own classes do not start without it.
    private val preferences = GlobalPreferences.instance(ApplicationProvider.getApplicationContext())
    private val wire = EngineWire()
    private val door = EngineChatDoor()
    private val server = ServerSocket(0, 50, InetAddress.getLoopbackAddress()).apply { soTimeout = 10_000 }

    @After
    fun close() = server.close()

    private val chats get() = wire.sent.filter { CHAT in it.url.toString() }

    private fun listenToTheServer(): Job {
        val there = "http://127.0.0.1:${server.localPort}/"
        wire.answer(CHAT) { it.proceed(it.request().newBuilder().url(there).build()) }
        return CoroutineScope(Dispatchers.IO).launch { EngineChat(door).of("key").collect {} }
    }

    @Test
    fun `an answer is what was written, and how to go on`() {
        val answer = """{"continuationContents":{"liveChatContinuation":{
            "continuations":[{"invalidationContinuationData":{"timeoutMs":1500,"continuation":"after"}}],
            "actions":[null,{},{"addChatItemAction":{"item":{"liveChatTextMessageRenderer":{"id":"a",
                "message":{"runs":[{"text":"high water"}]},"authorName":{"simpleText":"Tide Table"},
                "authorPhoto":{"thumbnails":[{"url":"https://picture"}]}}}}}]}}}"""
        wire.answer(CHAT) { EngineWire.answer(it, 200, answer) }

        val lot = door.request("key").answer()

        assertEquals("after" to 1500, lot.next to lot.waitMs)
        assertEquals(listOf("a", "high water", "Tide Table", "https://picture"), lot.items.last().run { listOf(id, message, authorName, authorPhoto) })
        val sent = Buffer().also { chats.single().body!!.writeTo(it) }.readUtf8()
        assertTrue("\"continuation\":\"key\"" in sent, sent)
    }

    @Test
    fun `an answer may be empty, but not an error`() {
        wire.answer(CHAT) { EngineWire.answer(it, 200, "{}") }
        door.request("key").answer().run {
            assertEquals(emptyList(), items)
            assertNull(next)
        }

        wire.answer(CHAT) { EngineWire.answer(it, 403, "{}") }
        assertFailsWith<IOException> { door.request("key").answer() }
    }

    @Test
    fun `closed while it waits for an answer, it lets the request go and asks no more`() {
        val listening = listenToTheServer()
        server.accept().use { asked ->
            asked.soTimeout = 5_000
            assertEquals('P'.code, asked.getInputStream().read()) // POST: it is on its way.
            listening.cancel()
            assertTrue(asked.getInputStream().readBytes().isNotEmpty()) // To the end: whoever asked has closed it.
        }

        runBlocking { withTimeout(5_000) { listening.join() } }
        Thread.sleep(500)

        assertEquals(1, chats.size)
    }

    @Test
    fun `closed as the answer breaks off, it asks no more`() {
        val listening = listenToTheServer()
        server.accept().use { listening.cancel() }

        Thread.sleep(1_000)

        assertEquals(1, chats.size)
    }
}
