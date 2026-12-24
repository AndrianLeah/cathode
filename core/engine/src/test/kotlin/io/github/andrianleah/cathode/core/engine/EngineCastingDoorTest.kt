package io.github.andrianleah.cathode.core.engine

import android.app.Activity
import android.app.Application
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.test.core.app.ApplicationProvider
import com.liskovsoft.mediaserviceinterfaces.data.Command
import com.liskovsoft.sharedutils.prefs.GlobalPreferences
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter
import com.liskovsoft.smartyoutubetv2.common.app.views.PlaybackView
import com.liskovsoft.smartyoutubetv2.common.app.views.ViewManager
import com.liskovsoft.youtubeapi.service.internal.MediaServiceData
import io.reactivex.subjects.PublishSubject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowPowerManager
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What a phone's commands do to the engine's own RemoteController: it breaks when an engine of another version has it otherwise. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class EngineCastingDoorTest {
    private class Root : Activity()
    private class Screen : Activity()
    private class Player : ComponentActivity() {
        val playback = EnginePlayback(this)
    }

    private val app = ApplicationProvider.getApplicationContext<Application>()

    /** A line for each time that the engine begins to listen. */
    private val lines = mutableListOf<PublishSubject<Command>>()
    private var wakes = 0
    private val door = EngineCastingDoor(app, wake = { wakes++ }) { PublishSubject.create<Command>().also(lines::add) }
    private val gate get() = EnginePlayback.gate
    private val scope = CoroutineScope(Dispatchers.Unconfined)

    private fun player() = PlaybackPresenter::class.java.getDeclaredField("sInstance").apply { isAccessible = true }.get(null)

    @BeforeTest
    fun `Cathode starts`() {
        forgetEngine()
        GlobalPreferences.instance(app)
        EngineSetup.screens(app, Root::class.java, Screen::class.java)
    }

    @AfterTest
    fun `the player is left`() {
        door.listen(false)
        gate.onLeft(forGood = true)
        forgetEngine()
    }

    private fun idle(seconds: Long) = shadowOf(Looper.getMainLooper()).idleFor(seconds, TimeUnit.SECONDS)

    private fun listening() = lines.count { it.hasObservers() }

    private fun listen() {
        door.listen(true)
        idle(11) // The engine takes its time.
    }

    private fun say(type: Int, video: String? = null) {
        lines.last().onNext(
            fake(
                "getType" to type, "getVideoId" to video, "getPlaylistId" to null, "getPlaylistIndex" to 0, "getCurrentTimeMs" to 0L,
                "getDeviceName" to "Maya's phone",
            ),
        )
        shadowOf(Looper.getMainLooper()).idle()
    }

    /** How many times the player's screen has been opened since the last look. */
    private fun opened(): Int = generateSequence { shadowOf(app).nextStartedActivity }.onEach {
        assertEquals(Screen::class.java.name, it.component!!.className)
    }.count()

    private fun <T> asking(ask: suspend () -> T): T {
        val answer: Deferred<T> = scope.async(start = CoroutineStart.UNDISPATCHED) { ask() }
        val end = System.currentTimeMillis() + 5_000
        while (!answer.isCompleted && System.currentTimeMillis() < end) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(5)
        }
        return answer.getCompleted()
    }

    @Test
    fun `the engine's player is made only to listen`() {
        door.listen(false)
        assertNull(player())

        listen()
        assertNotNull(player())
        assertEquals(1, listening())
    }

    @Test
    fun `it listens at once, or a cast sent meanwhile would be lost`() {
        door.listen(true)
        idle(0)
        assertEquals(1, listening())
        idle(11) // When the engine would have.
        assertEquals(1, lines.size)

        door.listen(false)
        door.listen(true)
        assertEquals(1, listening())
    }

    @Test
    fun `it listens on one line, until told to stop`() {
        listen()
        listen()
        assertEquals(1, listening())

        door.listen(false)
        idle(60)
        assertEquals(0, listening())

        listen()
        assertEquals(1, listening())
    }

    @Test
    fun `it listens again after a command that the engine fails on`() {
        listen()
        lines.last().onNext(fake("getType" to Command.TYPE_OPEN_VIDEO)) // And nothing else.
        assertEquals(0, listening())

        idle(11)
        assertEquals(1, listening())
        say(Command.TYPE_OPEN_VIDEO, "a")
        assertEquals(1, opened())
    }

    @Test
    fun `each phone that connects is told of`() {
        var phones = 0
        scope.launch { door.connections.collect { phones++ } }
        listen()
        say(Command.TYPE_IDLE)
        assertEquals(0, phones)
        say(Command.TYPE_CONNECTED)
        say(Command.TYPE_CONNECTED)
        assertEquals(2, phones)
    }

    @Test
    fun `a code comes as the service writes it, or not at all`() {
        val wire = EngineWire()
        wire.answer("api/lounge") {
            val answer = when (it.request().url.pathSegments.last()) {
                "generate_screen_id" -> """{"screenId":"screen","screenIdSecret":"secret"}"""
                "get_lounge_token_batch" -> """{"screens":[{"loungeToken":"token"}]}"""
                else -> "482917306554"
            }
            EngineWire.answer(it, 200, answer)
        }
        assertEquals("482917306554", asking(door::code)!!.filter(Char::isDigit))
        assertNotNull(MediaServiceData.instance().screenId)

        asking(door::forget)
        assertNull(MediaServiceData.instance().screenId)

        wire.answer("api/lounge") { EngineWire.answer(it, 503, "") }
        assertFailsWith<Exception> { asking(door::code) }
    }

    @Test
    fun `a cast opens the player once`() {
        listen()
        say(Command.TYPE_OPEN_VIDEO, "a")

        assertEquals(1, opened())
        assertTrue(gate.byPhone)
        gate.onShown()
    }

    @Test
    fun `a cast during another video goes into the same player`() {
        listen()
        say(Command.TYPE_OPEN_VIDEO, "a")
        opened()
        ViewManager.instance(app).addTop(Robolectric.buildActivity(Screen::class.java).get())
        gate.onShown()

        say(Command.TYPE_OPEN_VIDEO, "b")
        idle(10)
        assertEquals(0, opened())
        assertEquals("b", EnginePlayback.presenter(app).video.videoId)
    }

    @Test
    fun `a player left within five seconds stays closed`() {
        listen()
        say(Command.TYPE_OPEN_VIDEO, "a")
        gate.onShown()
        opened()
        gate.onLeft(forGood = true) // Back.
        idle(10)
        assertEquals(0, opened())

        say(Command.TYPE_OPEN_VIDEO, "b")
        gate.onShown()
        assertEquals(1, opened())
        gate.onLeft(forGood = false) // Home.
        idle(10)
        assertEquals(0, opened())
    }

    @Test
    fun `a player that Android has not let through is tried once more`() {
        listen()
        say(Command.TYPE_OPEN_VIDEO, "a")
        opened()
        idle(10)
        assertEquals(1, opened())
    }

    @Test
    fun `Play on the phone brings the player back`() {
        listen()
        say(Command.TYPE_OPEN_VIDEO, "a")
        gate.onShown()
        opened()
        val old = idle<PlaybackView>() // The engine still has it.
        EnginePlayback.presenter(app).setView(old)

        gate.onLeft(forGood = true)
        say(Command.TYPE_PLAY)
        assertEquals(1, opened())
        assertTrue(gate.hasVideo)
    }

    @Test
    fun `a player that is closing keeps its place, whatever the line says meanwhile`() {
        listen()
        EnginePlayback.open(app, "a")
        val playback = Robolectric.buildActivity(Player::class.java).get().playback
        playback.onCreate()
        gate.onLeft(forGood = true) // Back: the engine writes down the place only when the screen has gone.
        say(Command.TYPE_IDLE)
        assertNotNull(EnginePlayback.presenter(app).player)

        playback.onDestroy()
        say(Command.TYPE_IDLE)
        assertNull(EnginePlayback.presenter(app).player)
    }

    @Test
    fun `what brings the player to the front ends the TV's screen saver`() {
        listen()
        for (type in listOf(Command.TYPE_CONNECTED, Command.TYPE_IDLE, Command.TYPE_GET_STATE, Command.TYPE_NEXT, Command.TYPE_DISCONNECTED)) say(type)
        assertEquals(0, wakes)

        say(Command.TYPE_OPEN_VIDEO, "a")
        assertEquals(1, wakes)
        gate.onShown()
        gate.onLeft(forGood = false) // The screen saver has come over a video that was paused.
        say(Command.TYPE_PLAY)
        assertEquals(2, wakes)
        say(Command.TYPE_NEXT)
        assertEquals(3, wakes)
        say(Command.TYPE_PAUSE)
        assertEquals(3, wakes)
    }

    @Test
    fun `it is Android that wakes the TV, for a moment`() {
        app.wakeTv()
        val lock = ShadowPowerManager.getLatestWakeLock()
        assertTrue(lock.isHeld)
        idle(2)
        assertFalse(lock.isHeld)
    }

    @Test
    fun `with no player, what is of no video opens none`() {
        listen()
        for (type in listOf(Command.TYPE_NEXT, Command.TYPE_PREVIOUS, Command.TYPE_GET_STATE, Command.TYPE_STOP, Command.TYPE_CONNECTED, Command.TYPE_DISCONNECTED)) say(type)
        idle(10)
        assertEquals(0, opened())
        assertFalse(gate.hasVideo)
    }

    @Test
    fun `Pause, a place and subtitles open no video of before`() {
        listen()
        say(Command.TYPE_OPEN_VIDEO, "a")
        gate.onShown()
        opened()
        gate.onLeft(forGood = true) // Back.
        for (type in listOf(Command.TYPE_PAUSE, Command.TYPE_SEEK)) say(type)
        say(Command.TYPE_SUBTITLES, "a")
        idle(10)
        assertEquals(0, opened())
        assertFalse(gate.hasVideo)
    }

    @Test
    fun `a video that you open yourself is not a phone's`() {
        listen()
        say(Command.TYPE_OPEN_VIDEO, "a")
        opened()
        EnginePlayback.open(app, "b")
        assertEquals(1, opened())
        assertFalse(gate.byPhone)
    }
}
