package io.github.andrianleah.cathode

import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import androidx.test.core.app.ApplicationProvider
import io.github.andrianleah.cathode.core.model.Phase
import io.github.andrianleah.cathode.core.model.Progress
import io.github.andrianleah.cathode.core.testing.FakePlayer
import io.github.andrianleah.cathode.core.testing.PlayerSamples
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowSystemClock

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [AndroidSession::class])
class PlayerSessionTest {
    private val player = FakePlayer()
    private val session = PlayerSession(ApplicationProvider.getApplicationContext(), player)
    private val android = Shadow.extract<AndroidSession>(session.session)

    /** Runs [test] while the session follows the player. */
    private fun followed(test: suspend () -> Unit) = runTest(UnconfinedTestDispatcher()) {
        backgroundScope.launch { session.follow() }
        test()
    }

    private fun say(phase: Phase) = player.state.update { it.copy(phase = phase) }
    private fun moveTo(ms: Long) = player.progress.update { it.copy(positionMs = ms) }

    @Test
    fun `it says what plays, how long it is, and where it is`() = followed {
        assertEquals("Northern lights over a still lake", android.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE))
        assertEquals("Polar Notes", android.metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST))
        assertEquals(1_810_000L, android.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION))
        assertEquals(PlaybackState.STATE_PLAYING, android.last.state)
        assertEquals(754_000L, android.last.position)
        assertEquals(1f, android.last.playbackSpeed)
    }

    @Test
    fun `it says each change of what the video does`() = followed {
        say(Phase.Paused)
        assertEquals(PlaybackState.STATE_PAUSED, android.last.state)
        assertEquals(0f, android.last.playbackSpeed)
        say(Phase.Loading)
        assertEquals(PlaybackState.STATE_BUFFERING, android.last.state)
        say(Phase.Upcoming("Premieres tomorrow"))
        assertEquals(PlaybackState.STATE_STOPPED, android.last.state)
        say(Phase.Failed("This video is private."))
        assertEquals(PlaybackState.STATE_ERROR, android.last.state)
        assertEquals("This video is private.", android.last.errorMessage)
    }

    @Test
    fun `Android reckons where the video is, and hears of it only when that is wrong`() = followed {
        repeat(20) {
            ShadowSystemClock.advanceBy(Duration.ofMillis(500))
            moveTo(754_000L + (it + 1) * 500)
        }
        assertEquals(1, android.states.size)

        moveTo(1_200_000)
        assertEquals(listOf(754_000L, 1_200_000L), android.states.map { it.position })
    }

    @Test
    fun `its reckoning follows the speed`() = followed {
        player.state.update { it.copy(speed = 2f) }
        assertEquals(2f, android.last.playbackSpeed)
        ShadowSystemClock.advanceBy(Duration.ofSeconds(10))
        moveTo(774_000)
        assertEquals(2, android.states.size)
    }

    @Test
    fun `what is asked of it reaches the player`() = followed {
        with(android.callback!!) {
            onPause()
            onPlay()
            onStop()
            onSeekTo(60_000)
            onSkipToNext()
            onSkipToPrevious()
        }
        assertEquals(listOf("pause", "play", "pause", "seekTo 60000", "next", "previous"), player.calls)
    }

    @Test
    fun `it seeks no further than the video goes`() = followed {
        android.callback!!.onSeekTo(-5_000)
        android.callback!!.onSeekTo(9_000_000)
        assertEquals(listOf("seekTo 0", "seekTo 1810000"), player.calls)
    }

    @Test
    fun `a live stream has no length to tell, but you can go back in it`() = followed {
        player.state.value = PlayerSamples.live
        player.progress.value = PlayerSamples.liveProgress

        assertFalse(android.metadata!!.containsKey(MediaMetadata.METADATA_KEY_DURATION))
        assertTrue(android.last.actions and PlaybackState.ACTION_SEEK_TO != 0L)
        android.callback!!.onSeekTo(1_000)
        assertEquals(listOf("seekTo 1000"), player.calls)
    }

    @Test
    fun `there is nowhere to seek before the length is known`() = followed {
        player.progress.value = Progress()
        assertEquals(0L, android.last.actions and PlaybackState.ACTION_SEEK_TO)
        assertFalse(android.metadata!!.containsKey(MediaMetadata.METADATA_KEY_DURATION))
        android.callback!!.onSeekTo(1_000)
        assertEquals(emptyList(), player.calls)
    }

    @Test
    fun `Android turns to it only while the screen is in front, and it ends with the screen`() = runTest(UnconfinedTestDispatcher()) {
        assertFalse(android.active)
        val front = launch { session.follow() }
        assertTrue(android.active)
        front.cancelAndJoin()
        assertFalse(android.active)
        assertFalse(android.released)
        session.release()
        assertTrue(android.released)
    }
}

/** Android's side of the session, which Robolectric leaves out: it keeps what it is told. */
@Implements(MediaSession::class)
class AndroidSession {
    val states = mutableListOf<PlaybackState>()
    val last get() = states.last()
    var metadata: MediaMetadata? = null
        private set
    var callback: MediaSession.Callback? = null
        private set
    var active = false
        private set
    var released = false
        private set

    @Suppress("TestFunctionName", "unused", "UNUSED_PARAMETER")
    @Implementation
    protected fun __constructor__(context: Context, tag: String) = Unit

    @Implementation
    protected fun setPlaybackState(state: PlaybackState?) {
        states += state!!
    }

    @Implementation
    protected fun setMetadata(metadata: MediaMetadata?) {
        this.metadata = metadata
    }

    @Implementation
    protected fun setCallback(callback: MediaSession.Callback?) {
        this.callback = callback
    }

    @Implementation
    protected fun setActive(active: Boolean) {
        this.active = active
    }

    @Implementation
    protected fun release() {
        released = true
    }
}
