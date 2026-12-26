package io.github.andrianleah.cathode.feature.player

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import io.github.andrianleah.cathode.core.model.Phase
import io.github.andrianleah.cathode.core.model.PlayerState
import io.github.andrianleah.cathode.core.testing.PlayerSamples
import kotlinx.coroutines.flow.update
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NoticesTest : PlayerScreenTest() {
    private fun phase(phase: Phase) = change { it.copy(phase = phase) }

    /** Time goes on by itself while the indicator turns, so these tests move it. */
    private fun still() {
        tv.compose.mainClock.autoAdvance = false
    }

    private fun pass(ms: Long) = tv.compose.mainClock.advanceTimeBy(ms)

    @Test
    fun `a short wait shows nothing, a longer one the indicator in the middle`() {
        show()
        still()
        tv.compose.runOnUiThread { player.state.value = player.state.value.copy(phase = Phase.Loading) }
        pass(400)
        assertGone("loading")
        pass(200)
        assertThere("loading")
        assertEquals(960f to 540f, tv.bounds("loading").center.run { x to y })

        tv.compose.runOnUiThread { player.state.value = player.state.value.copy(phase = Phase.Playing) }
        pass(500)
        assertGone("loading")
    }

    @Test
    fun `while it waits the controls still answer`() {
        show()
        still()
        tv.compose.runOnUiThread { player.state.value = player.state.value.copy(phase = Phase.Loading) }
        pass(600)

        pressOk()
        pass(300)
        assertThere("loading", "play")
        tv.press(Key.DirectionRight)
        pressOk()
        pass(300)

        assertEquals(listOf("next"), player.calls)
        pass(10_000)
        assertThere("play") // They wait for the video to play before they go.
    }

    @Test
    fun `a failure that the engine mends within a second is not shown`() {
        show()
        phase(Phase.Failed("This video is private"))
        later(900)
        assertGone("message title")
        phase(Phase.Playing)
        later(2_000)

        assertGone("message title")
    }

    @Test
    fun `a video that cannot play says why, and its button leaves`() {
        show()
        pressOk()
        phase(Phase.Failed("This video is private"))
        later(1_100)

        assertGone("video title", "bar", "play")
        tv.compose.onNodeWithTag("message title").assertTextEquals("This video can't play")
        tv.compose.onNodeWithTag("message body").assertTextEquals("This video is private")
        assertEquals(960f, tv.bounds("message shape").center.x, 0.5f)
        tv.compose.onNodeWithText("Go back").assertIsFocused()
        tv.press(Key.DirectionDown)
        tv.press(Key.DirectionLeft)
        assertGone("play", "bar")
        tv.compose.onNodeWithText("Go back").assertIsFocused()
        pressOk()

        tv.compose.runOnIdle { assertEquals(1, leaves) }
    }

    @Test
    fun `Back leaves a video that cannot play`() {
        show()
        phase(Phase.Failed("This video is private"))
        later(1_100)

        tv.back()

        tv.compose.runOnIdle { assertEquals(1, leaves) }
    }

    @Test
    fun `when the next video starts the message goes, and the controls are not there`() {
        show()
        pressOk()
        phase(Phase.Failed("This video is private"))
        later(1_100)

        change { it.copy(video = null, phase = Phase.Loading) }
        change { it.copy(video = PlayerSamples.upNext.cards[0]) }
        phase(Phase.Playing)
        later(500)

        assertVideo()
        assertHasFocus()
        pressOk()
        assertControls()
    }

    @Test
    fun `a video that has not begun says when, and does not blink as the engine asks again`() {
        show()
        phase(Phase.Upcoming("Live in 25 minutes"))
        later(1_100)
        tv.compose.onNodeWithTag("message title").assertTextEquals("This video hasn't started yet")
        tv.compose.onNodeWithTag("message body").assertTextEquals("Live in 25 minutes")

        change { it.copy(video = null, phase = Phase.Loading) }
        assertThere("message title")
        change { it.copy(video = PlayerSamples.video.video) }
        later(2_000)
        assertThere("message title")
        assertGone("loading")
        phase(Phase.Upcoming("Live in 24 minutes"))
        tv.compose.onNodeWithTag("message body").assertTextEquals("Live in 24 minutes")

        phase(Phase.Playing)
        later(500)
        assertVideo()
    }

    @Test
    fun `without a reason it says what to do`() {
        show()
        phase(Phase.Failed(""))
        later(1_100)

        tv.compose.onNodeWithTag("message body").assertTextEquals("Try another one, or come back later.")
        phase(Phase.Upcoming(""))
        tv.compose.onNodeWithTag("message body").assertTextEquals("Cathode starts it as soon as it can.")
    }

    /** While the indicator turns: see [still]. */
    private fun now(how: (PlayerState) -> PlayerState) = tv.compose.runOnUiThread { player.state.update(how) }

    private fun now(phase: Phase) = now { it.copy(phase = phase) }

    private fun online(online: Boolean) = tv.compose.runOnUiThread { connection.online.value = online }

    private fun assertSays(title: String, body: String) {
        tv.compose.onNodeWithTag("message title").assertTextEquals(title)
        tv.compose.onNodeWithTag("message body").assertTextEquals(body)
    }

    private fun assertOffline() = assertSays("You're offline", "Cathode picks up where you left off when the connection is back.")

    @Test
    fun `a video that waits without a connection says so, and goes on once it is back`() {
        show()
        still()
        online(false)
        pass(60_000)
        assertVideo() // What was loaded still plays.

        now(Phase.Loading)
        pass(9_500)
        assertThere("loading")
        assertGone("message title")
        pass(1_000)
        assertGone("loading")
        assertOffline()
        tv.compose.onNodeWithText("Go back").assertIsFocused()

        online(true)
        pass(500)
        assertGone("message title")
        assertThere("loading")
        now(Phase.Playing)
        pass(500)
        assertVideo()
        assertHasFocus()
    }

    @Test
    fun `a video opened without a connection says so too, whatever the engine tries, and its button leaves`() {
        player.state.value = PlayerState()
        connection.online.value = false
        show(forMs = 0)
        still()
        pass(1_000)
        now { it.copy(video = PlayerSamples.video.video) }
        pass(10_500)
        assertOffline()
        repeat(3) { time ->
            now { it.copy(video = it.video?.copy(title = "Again $time")) }
            pass(1_000)
            assertOffline()
        }
        pressOk()
        tv.compose.runOnIdle { assertEquals(1, leaves) }
    }

    @Test
    fun `a video that never gets to play is asked for again, and says that it cannot until it does`() {
        show()
        still()
        now(Phase.Loading)
        pass(39_000)
        assertThere("loading")
        assertGone("message title")
        assertEquals(emptyList(), player.calls)
        pass(1_500)
        assertGone("loading")
        assertSays("This video can't play", "Try another one, or come back later.")
        pass(60_000)
        assertEquals(listOf("tryAgain"), player.calls) // The engine may have stopped trying.

        online(false)
        pass(10_500)
        assertOffline()
        online(true)
        now(Phase.Playing)
        pass(500)
        assertVideo()
    }

    @Test
    fun `it waits only while it is seen, and anew once you are back`() {
        show()
        still()
        inFront(false)
        now(Phase.Loading) // The engine lets the video go.
        pass(120_000)
        inFront(true)
        pass(35_000)
        assertThere("loading")
        assertGone("message title")
        pass(6_000)
        assertThere("message title")

        inFront(false)
        pass(10_000)
        inFront(true)
        pass(1_000)
        assertThere("loading")
        assertGone("message title")
    }

    @Test
    fun `what is read beside a video that waits stays, and what there is to say of the video comes after`() {
        show()
        open("description")
        still()
        online(false)
        now(Phase.Loading)
        pass(60_000)
        assertThere("description pane")
        assertGone("message title")

        online(true)
        pass(60_000)
        assertThere("description pane")
        online(false)
        pass(11_000)
        tv.back() // To the controls, which it was opened from.
        pass(500)
        assertOffline()
    }

    @Test
    fun `each video has its own time to begin`() {
        show()
        still()
        now(Phase.Loading)
        pass(35_000)
        now { it.copy(video = PlayerSamples.upNext.cards[0]) }
        pass(35_000)
        assertThere("loading")
        assertGone("message title")
    }

    private fun staysOn() = tv.compose.runOnIdle {
        (tv.compose.onRoot().fetchSemanticsNode().root as ViewRootForTest).view.keepScreenOn
    }

    @Test
    fun `the TV stays on while the video plays or loads, and may sleep once it does neither`() {
        show()
        assertTrue(staysOn())
        change { it.copy(phase = Phase.Loading) }
        assertTrue(staysOn())
        listOf(Phase.Paused, Phase.Upcoming("Tomorrow."), Phase.Failed("Gone.")).forEach { still ->
            change { it.copy(phase = still) }
            assertFalse(staysOn(), "$still")
        }
        change { it.copy(phase = Phase.Playing) }
        assertTrue(staysOn())
    }

    @Test
    fun `nor does it stay on for a video that waits for a connection`() {
        show()
        still()
        online(false)
        now(Phase.Loading)
        pass(9_500)
        assertTrue(staysOn())
        pass(1_000)
        assertFalse(staysOn())
        online(true)
        pass(500)
        assertTrue(staysOn())
    }
}
