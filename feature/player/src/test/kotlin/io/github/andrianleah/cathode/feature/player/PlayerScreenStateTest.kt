package io.github.andrianleah.cathode.feature.player

import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.NativeKeyEvent
import io.github.andrianleah.cathode.core.model.Opinion
import io.github.andrianleah.cathode.core.model.Phase
import io.github.andrianleah.cathode.core.model.Progress
import io.github.andrianleah.cathode.core.model.SegmentKind
import io.github.andrianleah.cathode.core.model.YourSide
import io.github.andrianleah.cathode.core.testing.FakeConnection
import io.github.andrianleah.cathode.core.testing.FakePlayer
import io.github.andrianleah.cathode.core.testing.PlayerSamples
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals

/** Which pane stands beside the video, and what the player hears of it. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class PlayerScreenStateTest {
    private val player = FakePlayer(PlayerSamples.beach)
    private lateinit var screen: PlayerScreenState

    private fun test(body: TestScope.() -> Unit) = runTest {
        screen = PlayerScreenState(player, FakeConnection(), backgroundScope, skips = { SegmentKind.entries.toSet() })
        backgroundScope.launch { screen.notices.follow() }
        runCurrent()
        body()
    }

    private fun calls() = player.calls.toList().also { player.calls.clear() }

    private fun press(code: Int) = listOf(NativeKeyEvent.ACTION_DOWN, NativeKeyEvent.ACTION_UP).forEach { screen.onKey(KeyEvent(NativeKeyEvent(it, code))) }

    private val panes = Showing.entries.filter { it.isBeside }

    @Test
    fun `seven things stand beside the video`() = assertEquals(
        listOf("Settings", "Captions", "Comments", "Chat", "Description", "Save", "Channel"), panes.map { it.name },
    )

    @Test
    fun `the player hears once that something is read, and once that it no longer is`() = test {
        for (pane in panes) {
            screen.open(pane)
            assertEquals(pane, screen.showing)
            assertEquals(listOf("reading true"), calls(), "$pane")

            screen.onBack()
            assertEquals(Showing.Controls, screen.showing)
            assertEquals(listOf("reading false"), calls(), "$pane")
        }
    }

    @Test
    fun `the channel's card goes back to where it was opened`() = test {
        screen.open(Showing.Channel)
        screen.onBack()
        assertEquals(Showing.Controls to Showing.Channel, screen.showing to screen.before)

        screen.open(Showing.Description)
        screen.open(Showing.Channel)
        screen.onBack()
        assertEquals(Showing.Description, screen.showing)
        assertEquals(listOf("reading true", "reading false", "reading true"), calls())
        screen.onBack()
        assertEquals(Showing.Controls to Showing.Description, screen.showing to screen.before)
    }

    @Test
    fun `while you seek from it, it is still read`() = test {
        screen.open(Showing.Comments)
        press(NativeKeyEvent.KEYCODE_MEDIA_FAST_FORWARD)
        assertEquals(Showing.Seeking, screen.showing)

        screen.onBack()

        assertEquals(Showing.Comments, screen.showing)
        assertEquals(listOf("reading true"), calls())
    }

    @Test
    fun `another video while you seek from it leaves the video alone`() = test {
        screen.open(Showing.Comments)
        press(NativeKeyEvent.KEYCODE_MEDIA_FAST_FORWARD)

        player.state.value = PlayerSamples.video
        testScheduler.advanceTimeBy(10_000)

        assertEquals(Showing.Video, screen.showing)
        assertEquals(listOf("reading true", "reading false"), calls())
    }

    @Test
    fun `another video closes what was about the one before`() = test {
        for (pane in panes) {
            player.state.value = PlayerSamples.beach
            runCurrent()
            screen.open(pane)

            player.state.value = PlayerSamples.video
            runCurrent()

            val stays = pane == Showing.Settings || pane == Showing.Captions
            assertEquals(if (stays) pane else Showing.Video, screen.showing, "$pane")
        }
    }

    @Test
    fun `more that is known of the same video closes nothing`() = test {
        screen.open(Showing.Comments)

        player.state.update { it.copy(about = it.about?.copy(likes = "120K"), upNext = null) }
        runCurrent()

        assertEquals(Showing.Comments, screen.showing)
    }

    @Test
    fun `whatever the video does, it stays open`() = test {
        screen.open(Showing.Comments)
        for (phase in listOf(Phase.Paused, Phase.Loading, Phase.Playing, Phase.Paused)) {
            player.state.update { it.copy(phase = phase) }
            runCurrent()
            testScheduler.advanceTimeBy(60_000)
            assertEquals(Showing.Comments, screen.showing, "$phase")
        }
    }

    /** The video of the drawings, its marked parts too, plays from [fromS] on, for two seconds. */
    private fun TestScope.plays(fromS: Int) {
        player.state.value = PlayerSamples.video.copy(segments = PlayerSamples.segments)
        for (half in 0..4) {
            player.progress.value = Progress(fromS * 1_000L + half * 500, PlayerSamples.progress.durationMs)
            runCurrent()
        }
    }

    @Test
    fun `an outro is skipped beside the comments too, by going to the end, where the next video waits`() = test {
        plays(1_717)
        screen.open(Showing.Comments)
        calls()

        plays(1_719)

        assertEquals(listOf("seekTo 1810000"), calls())
        assertEquals(Showing.Comments, screen.showing)
        assertEquals(null, screen.skipped)
        screen.onBack()
        screen.onBack()
        assertEquals(SegmentKind.Outro, screen.skipped?.kind)
    }

    @Test
    fun `no part is skipped while you aim, and it is once you give up`() = test {
        plays(637)
        press(NativeKeyEvent.KEYCODE_MEDIA_REWIND)
        plays(639)
        assertEquals(listOf(), calls())

        screen.onBack()
        plays(641)

        assertEquals(listOf("seekTo 710000"), calls())
    }

    @Test
    fun `without an account there is nothing to save to`() = test {
        for (pane in listOf(Showing.Save, Showing.Channel)) {
            player.state.value = PlayerSamples.beach.copy(yours = YourSide(subscribed = true, Opinion.None))
            runCurrent()
            screen.open(pane)

            player.state.update { it.copy(yours = null) }
            runCurrent()

            assertEquals(if (pane == Showing.Save) Showing.Controls else pane, screen.showing)
        }
    }
}
