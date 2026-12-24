package io.github.andrianleah.cathode.core.engine

import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.liskovsoft.mediaserviceinterfaces.data.Command
import com.liskovsoft.sharedutils.prefs.GlobalPreferences
import com.liskovsoft.youtubeapi.lounge.LoungeService
import io.reactivex.disposables.Disposable
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.asResponseBody
import okio.Pipe
import okio.buffer
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowLog
import java.net.UnknownHostException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Semaphore
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val SCREEN = "screen-of-this-tv"
private const val SECRET = "secret-of-this-tv"
private const val TOKEN = "token-of-this-tv"
private const val SESSION = "session-one"

/** The line to the phones, over the service's own words and none of its servers. */
@RunWith(RobolectricTestRunner::class)
class PhoneLineTest {
    private val wire: EngineWire
    private val heard = CopyOnWriteArrayList<Command>()
    private val asked = CopyOnWriteArrayList<String>()
    private val rests = CopyOnWriteArrayList<Long>()
    private val awake = Semaphore(0)
    @Volatile private var online = true
    @Volatile private var refused = false
    @Volatile private var back = false

    /** What the service says while the line is open: closed and new at each opening. */
    @Volatile private var speech = Pipe(1L shl 20)
    private var listening: Disposable? = null

    init {
        GlobalPreferences.instance(ApplicationProvider.getApplicationContext())
        wire = EngineWire()
    }

    private val service = Interceptor { chain ->
        val url = chain.request().url
        val what = if (url.queryParameter("RID") == "rpc") "line" else url.pathSegments.last()
        asked += what
        if (!online) throw UnknownHostException("no network")
        when (what) {
            "generate_screen_id" -> EngineWire.answer(chain, 200, """{"screenId":"$SCREEN","screenIdSecret":"$SECRET"}""")
            "get_lounge_token_batch" -> EngineWire.answer(chain, 200, """{"screens":[{"screenId":"$SCREEN","loungeToken":"$TOKEN"}]}""")
            "bind" -> if (refused) EngineWire.answer(chain, 401, "") else EngineWire.answer(chain, 200, "99\n[[0,[\"c\",\"$SESSION\",\"\",8]\n]\n,[1,[\"S\",\"group\"]]\n,[2,[\"loungeStatus\",{}]]\n]\n")
            else -> {
                assertEquals(listOf(SESSION, "group", TOKEN), listOf("SID", "gsessionid", "loungeIdToken").map(url::queryParameter))
                speech = Pipe(1L shl 20)
                Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("")
                    .body(speech.source.buffer().asResponseBody("text/plain".toMediaType(), -1)).build()
            }
        }
    }

    private val line = PhoneLine(OkHttpClient.Builder().addInterceptor(service).build()) {
        rests += it
        awake.acquire()
        back
    }

    @BeforeTest
    fun `as if never used before`() {
        LoungeService.instance().resetData()
        wire.answer("api/lounge", service)
    }

    @AfterTest
    fun close() = listening?.dispose() ?: Unit

    private fun listen() {
        listening = line.commands().subscribe { heard += it }
    }

    private fun waitUntil(what: String, met: () -> Boolean) {
        val end = System.currentTimeMillis() + 5_000
        while (!met()) {
            shadowOf(Looper.getMainLooper()).idle()
            check(System.currentTimeMillis() < end) { "never: $what; asked $asked, rests $rests" }
            Thread.sleep(5)
        }
    }

    private fun opened(times: Int = 1) = waitUntil("open $times") { asked.count { it == "line" } == times }

    private fun say(vararg commands: String) {
        val body = commands.withIndex().joinToString("\n,", "[", "\n]\n") { (at, command) -> "[$at,$command]" }
        speech.sink.write(okio.Buffer().writeUtf8("${body.length}\n$body"), body.length + "${body.length}\n".length.toLong())
        speech.sink.flush()
    }

    private fun waitFor(vararg types: Int) = waitUntil("heard ${types.toList()}, but ${heard.map { it.type }}") { heard.map { it.type } == types.toList() }

    @Test
    fun `what a phone says is heard, in order`() {
        listen()
        opened()
        say("""["remoteConnected",{"id":"phone","name":"Maya's phone"}]""")
        say("""["noop"]""")
        say("[\"noop\"]\n", """["setPlaylist",{"videoId":"a","currentTime":"12.5","listId":"list","currentIndex":"0"}]""", """["pause"]""")

        waitFor(Command.TYPE_CONNECTED, Command.TYPE_IDLE, Command.TYPE_IDLE, Command.TYPE_OPEN_VIDEO, Command.TYPE_PAUSE)
        assertEquals("a", heard[3].videoId)
        assertEquals("list", heard[3].playlistId)
        assertEquals(12_500, heard[3].currentTimeMs)
        assertEquals(listOf("generate_screen_id", "get_lounge_token_batch", "bind", "line"), asked)
    }

    @Test
    fun `what it does not understand is passed over`() {
        listen()
        opened()
        say("""["setPlaylist"]""", "null", """[]""", """["later than this engine",{}]""", """["play"]""")
        say("7", "\"\"")
        say("""["next"]""")

        waitFor(Command.TYPE_UNDEFINED, Command.TYPE_PLAY, Command.TYPE_NEXT)
        assertEquals(1, asked.count { it == "line" })
    }

    @Test
    fun `a line that ends is opened again after a while`() {
        listen()
        opened()
        speech.sink.close()
        waitUntil("rests") { rests.size == 1 }
        assertEquals(1, asked.count { it == "line" })

        awake.release()
        opened(2)
        say("""["play"]""")
        waitFor(Command.TYPE_PLAY)
        assertEquals(listOf(3_000L), rests)
    }

    @Test
    fun `refused, it asks for another token and tries again`() {
        refused = true
        listen()
        waitUntil("rests") { rests.size == 1 }
        refused = false
        awake.release()
        opened()
        assertEquals(listOf("generate_screen_id", "get_lounge_token_batch", "bind", "get_lounge_token_batch", "bind", "line"), asked)
    }

    @Test
    fun `without a network it asks ever more seldom, and is there again with it`() {
        online = false
        listen()
        repeat(6) { times ->
            waitUntil("rest $times") { rests.size == times + 1 }
            if (times < 5) awake.release()
        }
        assertEquals(listOf(6_000L, 12_000, 24_000, 30_000, 30_000, 30_000), rests)
        assertEquals(6, asked.size)

        online = true
        awake.release()
        opened()
        say("""["play"]""")
        waitFor(Command.TYPE_PLAY)

        speech.sink.close()
        waitUntil("rests") { rests.size == 7 }
        assertEquals(3_000L, rests.last())
    }

    @Test
    fun `once the network is back it begins again with short rests`() {
        online = false
        listen()
        repeat(4) { times ->
            waitUntil("rest $times") { rests.size == times + 1 }
            back = times == 2
            awake.release()
        }
        waitUntil("rest 4") { rests.size == 5 }
        assertEquals(listOf(6_000L, 12_000, 24_000, 6_000, 12_000), rests)
    }

    /** The threads that hold a line. */
    private fun holding() = Thread.getAllStackTraces().values.count { stack -> stack.any { it.className.startsWith("${PhoneLine::class.java.name}$") } }

    @Test
    fun `told to stop, it lets the line go and asks no more`() {
        listen()
        opened()
        assertEquals(1, holding())

        listening!!.dispose()

        waitUntil("ended") { holding() == 0 }
        assertEquals(4, asked.size)
        assertEquals(emptyList(), rests)
    }

    @Test
    fun `told to stop while it rests, it ends`() {
        online = false
        listen()
        waitUntil("rests") { rests.size == 1 }
        listening!!.dispose()

        waitUntil("ended") { holding() == 0 }
        assertEquals(1, asked.size)
    }

    @Test
    fun `the log has nothing of who casts, or of what`() {
        listen()
        opened()
        say("""["remoteConnected",{"id":"phone-id","name":"Maya's phone","user":"maya@example.com"}]""", """["setPlaylist",{"videoId":"video-id"}]""")
        waitFor(Command.TYPE_CONNECTED, Command.TYPE_OPEN_VIDEO)
        speech.sink.close()
        waitUntil("rests") { rests.size == 1 }

        val log = ShadowLog.getLogs().joinToString("\n") { "${it.tag} ${it.msg} ${it.throwable}" }
        for (part in listOf(SCREEN, SECRET, TOKEN, SESSION, "phone-id", "aya", "video-id")) assertFalse(part in log, "$part in $log")
        assertTrue(heard.isNotEmpty())
    }
}
