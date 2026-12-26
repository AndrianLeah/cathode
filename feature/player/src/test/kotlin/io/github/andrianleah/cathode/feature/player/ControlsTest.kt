package io.github.andrianleah.cathode.feature.player

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import io.github.andrianleah.cathode.core.designsystem.token.CathodeColor
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.model.Opinion
import io.github.andrianleah.cathode.core.model.Phase
import io.github.andrianleah.cathode.core.model.Progress
import io.github.andrianleah.cathode.core.model.Tracks
import io.github.andrianleah.cathode.core.model.YourSide
import io.github.andrianleah.cathode.core.testing.PlayerSamples
import io.github.andrianleah.cathode.core.testing.assertNear
import io.github.andrianleah.cathode.core.testing.isAbout
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test

class ControlsTest : PlayerScreenTest() {
    private fun Color.isGrey(light: ClosedRange<Float>) = red in light && abs(red - green) < 0.02f && abs(red - blue) < 0.02f

    // What the remote does

    @Test
    fun `over the video alone, OK, Up and Down bring the controls`() {
        show()
        assertVideo()
        for (key in listOf(Key.DirectionCenter, Key.DirectionUp, Key.DirectionDown, Key.Enter)) {
            tv.press(key)
            assertControls()
            tv.back()
            assertVideo()
        }
        assertCalls() // The OK that brings them presses nothing.
        assertEquals(0, leaves)
    }

    @Test
    fun `over the video alone, Left and Right seek and Back leaves`() {
        show()
        tv.press(Key.DirectionRight)
        assertSeeking()
        tv.back()
        assertVideo()
        tv.press(Key.DirectionLeft)
        assertSeeking()
        tv.back()

        tv.back()

        tv.compose.runOnIdle { assertEquals(1, leaves) }
    }

    @Test
    fun `a service that reads the screen hears of every button, though Up next waits under them`() {
        tv.turnOnService()
        show()
        pressOk()
        later(1_000)

        val buttons = listOf("channel button", "description", "previous", "play", "next", "comments", "captions", "settings")
        assertEquals(buttons, buttons.filter(tv::isHeard))
    }

    @Test
    fun `a name written from right to left leaves the figures after it as they are`() {
        show()
        change { it.copy(video = it.video?.copy(channel = "Music - \u0645\u0632\u064A\u0643\u0627", details = "201M views")) }
        pressOk()

        // Without the mark after the name, "201" would go before it, as one more of its words.
        tv.compose.onNodeWithTag("video details").assertTextEquals("Music - \u0645\u0632\u064A\u0643\u0627\u200E · 201M views")
    }

    @Test
    fun `on the controls, Left and Right go from button to button and OK presses them`() {
        show()
        pressOk()
        tv.press(Key.DirectionRight)
        assertFocused("next")
        pressOk()
        tv.press(Key.DirectionLeft, times = 2)
        assertFocused("previous")
        pressOk()
        tv.press(Key.DirectionLeft)
        assertFocused("description")
        tv.press(Key.DirectionLeft, times = 2)
        assertFocused("channel button")
        tv.press(Key.DirectionRight, times = 5)
        assertFocused("captions")
        tv.press(Key.DirectionRight, times = 2)
        assertFocused("settings")

        assertCalls("next", "previous")
    }

    @Test
    fun `on the controls, Up seeks, Down brings Up next and Back leaves the video alone`() {
        show()
        pressOk()
        tv.press(Key.DirectionUp)
        assertSeeking()
        tv.press(Key.DirectionDown)
        assertControls()

        tv.press(Key.DirectionDown)
        assertUpNext()
        assertCalls("browsing true")
        tv.back()
        assertControls()
        assertCalls("browsing false")

        tv.back()
        assertVideo()
    }

    @Test
    fun `with nothing to come Down does nothing`() {
        show()
        change { it.copy(upNext = null) }
        pressOk()

        tv.press(Key.DirectionDown)

        assertControls()
        assertCalls()
    }

    @Test
    fun `play pauses, and paused it plays`() {
        show()
        pressOk()
        tv.compose.onNodeWithTag("play").assertContentDescriptionEquals("Pause")
        pressOk()
        change { it.copy(phase = Phase.Paused) }
        tv.compose.onNodeWithTag("play").assertContentDescriptionEquals("Play")
        pressOk()

        assertCalls("pause", "play")
    }

    @Test
    fun `OK held acts once`() {
        show()
        tv.hold(Key.DirectionCenter, ms = 2_000)
        assertControls()
        assertCalls()

        tv.hold(Key.DirectionCenter, ms = 2_000)

        assertCalls("pause")
    }

    @Test
    fun `Up held stops at the controls`() {
        show()
        tv.hold(Key.DirectionUp, ms = 2_000)

        assertControls()
    }

    @Test
    fun `the remote's own keys work at any time, pausing shows the controls and playing hides them`() {
        show()
        tv.press(Key.MediaPlayPause)
        assertCalls("pause")
        assertControls()
        change { it.copy(phase = Phase.Paused) }

        tv.press(Key.MediaPlayPause)
        assertCalls("play")
        assertVideo()
        change { it.copy(phase = Phase.Playing) }

        tv.press(Key.MediaPause)
        assertCalls("pause")
        assertControls()
        tv.press(Key.MediaPlay)
        assertCalls("play")
        assertVideo()

        tv.press(Key.MediaNext)
        tv.press(Key.MediaPrevious)
        assertCalls("next", "previous")
        assertVideo()

        tv.press(Key.MediaFastForward)
        assertSeeking()
        tv.back()
        tv.press(Key.MediaRewind)
        assertSeeking()
    }

    @Test
    fun `a video that something else pauses shows the controls`() {
        show()

        change { it.copy(phase = Phase.Paused) }

        assertControls()
    }

    // What they open

    @Test
    fun `each button opens what stands beside the video, and Back comes back to it`() {
        player.state.value = PlayerSamples.beach.copy(yours = YourSide(subscribed = true, Opinion.None))
        show()
        pressOk()
        for (tag in listOf("channel button", "description", "comments", "save", "captions", "settings")) {
            goTo(tag)
            pressOk()
            assertPane("${tag.substringBefore(' ')} pane")
            assertHasFocus()
            assertCalls("reading true")

            tv.back()

            assertControls(focus = tag)
            assertCalls("reading false")
        }
    }

    @Test
    fun `a chat takes the place of the comments`() {
        player.state.value = PlayerSamples.live
        show()
        pressOk()
        goTo("comments")
        tv.compose.onNodeWithTag("comments").assertContentDescriptionEquals("Live chat")
        pressOk()
        assertPane("chat pane")

        change { it.copy(about = it.about?.copy(chat = null, comments = PlayerSamples.beach.about?.comments)) }
        tv.back()

        assertControls(focus = "comments")
        tv.compose.onNodeWithTag("comments").assertContentDescriptionEquals("Comments")
    }

    @Test
    fun `until the service has told of the video there is nothing to open`() {
        player.state.value = PlayerSamples.beach.copy(about = null)
        show()
        pressOk()
        listOf("channel button", "description", "comments").forEach { tv.compose.onNodeWithTag(it).assertIsNotEnabled() }
        assertEquals("Q", tv.compose.onNodeWithTag("initial", useUnmergedTree = true).fetchSemanticsNode().config[SemanticsProperties.Text].single().text)
        tv.press(Key.DirectionLeft, times = 3)
        assertFocused("previous")

        change { PlayerSamples.beach }

        tv.press(Key.DirectionLeft, times = 2)
        assertFocused("channel button")
        tv.compose.onNodeWithTag("channel button").assertContentDescriptionEquals("About Quiet Hours")
    }

    @Test
    fun `a video without comments has nothing behind their button`() {
        player.state.value = PlayerSamples.beach.run { copy(about = about?.copy(comments = null)) }
        show()
        pressOk()

        tv.compose.onNodeWithTag("comments").assertIsNotEnabled()
        tv.press(Key.DirectionRight, times = 2)
        assertFocused("captions")
    }

    @Test
    fun `play and pause from a pane leave it open`() {
        player.state.value = PlayerSamples.beach
        show()
        open("comments")
        tv.press(Key.MediaPlayPause)
        change { it.copy(phase = Phase.Paused) }
        tv.press(Key.MediaPlay)
        change { it.copy(phase = Phase.Playing) }
        later(10_000)

        assertPane("comments pane")
        assertCalls("pause", "play")
    }

    // When they come and go

    @Test
    fun `left alone for three seconds they go, and a key keeps them for three more`() {
        show()
        pressOk()
        later(2_900)
        assertControls()
        tv.press(Key.DirectionRight)
        later(2_900)
        assertControls(focus = "next")

        later(600)

        assertVideo()
        assertHasFocus()
        pressOk()
        assertControls()
    }

    @Test
    fun `while the video is paused they stay`() {
        show()
        change { it.copy(phase = Phase.Paused) }
        later(60_000)
        assertControls()

        change { it.copy(phase = Phase.Playing) }
        later(3_500)

        assertVideo()
    }

    @Test
    fun `they fade in and out`() {
        show { }
        tv.compose.mainClock.autoAdvance = false
        pressOk()
        val shown = List(20) {
            tv.compose.mainClock.advanceTimeByFrame()
            runCatching { tv.drawn(tv.bounds("play")) { it.red > 0.3f }; true }.getOrDefault(false)
        }

        assertTrue(!shown.first() && shown.last(), "$shown")
    }

    @Test
    fun `a button that goes dark under the focus hands it on`() {
        show()
        pressOk()
        tv.press(Key.DirectionRight, times = 2)
        assertFocused("captions")

        change { it.copy(captions = Tracks()) }

        assertFocused("play")
        tv.press(Key.DirectionRight, times = 2)
        assertFocused("settings")
    }

    @Test
    fun `the next video leaves the controls as they are, with its own title`() {
        show()
        pressOk()
        tv.press(Key.DirectionRight)

        change { it.copy(video = PlayerSamples.upNext.cards[0], phase = Phase.Loading, segments = emptyList()) }

        assertControls(focus = "next")
        tv.compose.onNodeWithTag("video title").assertTextEquals("The lookout at the last bend, an hour before sunset")
    }

    // Where they stand

    @Test
    fun `everything stands where drawing 11 has it`() {
        show()
        pressOk()

        assertEquals(96f to 48f, tv.bounds("video title").run { left to top })
        assertEquals(64f, tv.bounds("video title").height)
        assertEquals(96f to 116f, tv.bounds("video details").run { left to top })
        assertNear(Rect(209f, 828f, 1711f, 884f), tv.bounds("bar"), px = 2f)
        assertEquals(96f to 856f, tv.bounds("position").run { left to center.y })
        assertEquals(1824f to 856f, tv.bounds("length").run { right to center.y })
        assertNear(Rect(96f, 912f, 176f, 992f), tv.bounds("channel button"))
        assertNear(Rect(184f, 912f, 401f, 992f), tv.bounds("description"), px = 2f)
        assertNear(Rect(800f, 912f, 880f, 992f), tv.bounds("previous"))
        assertNear(Rect(904f, 896f, 1016f, 1008f), tv.bounds("play"))
        assertNear(Rect(1040f, 912f, 1120f, 992f), tv.bounds("next"))
        assertNear(Rect(1640f, 912f, 1720f, 992f), tv.bounds("captions"))
        assertNear(Rect(1744f, 912f, 1824f, 992f), tv.bounds("settings"))
    }

    @Test
    fun `the bar keeps its ends as it goes from the controls to where you seek and back`() {
        show()
        pressOk()
        val bar = tv.bounds("bar")

        tv.press(Key.DirectionUp)
        assertSeeking()
        assertEquals(bar.translate(0f, 96f), tv.bounds("bar"))

        tv.back()
        pressOk()
        assertEquals(bar, tv.bounds("bar"))
    }

    @Test
    fun `as the video goes on only the time is composed again, not the bar`() {
        show()
        pressOk()
        fun goOn(what: String) = tv.composed(what) {
            repeat(4) {
                player.progress.value = player.progress.value.run { copy(positionMs = positionMs + 1_000) }
                tv.compose.waitForIdle()
            }
        }

        assertTrue(goOn("Position") >= 4)
        assertEquals(0, goOn("Bar"))
        assertEquals(0, goOn("Timeline"))
    }

    @Test
    fun `the bar shows where you are, what is loaded and the marked parts`() {
        player.state.value = player.state.value.copy(segments = PlayerSamples.segments)
        show { }
        pressOk()
        val bar = tv.bounds("bar")
        fun x(ms: Long) = bar.left + bar.width * ms / 1_810_000

        assertEquals(x(754_000), tv.drawn(bar) { it.isAbout(SysColor.primary) }.right, 6f)
        assertEquals(x(910_000), tv.drawn(bar) { it.isGrey(0.55f..0.75f) }.right, 6f) // Lighter than the track.
        val sponsors = tv.drawn(bar) { it.isAbout(CathodeColor.markPromotion) }
        assertEquals(x(640_000), sponsors.left, 2f)
        assertEquals(x(1_240_000), sponsors.right, 2f)
    }

    @Test
    fun `the parts of a video never stay on the bar of the next`() {
        player.state.value = player.state.value.copy(segments = PlayerSamples.segments)
        show { }
        pressOk()

        tv.compose.runOnIdle { player.progress.value = Progress() }
        change { it.copy(video = PlayerSamples.upNext.cards[0], segments = emptyList(), chapters = emptyList()) }
        tv.compose.runOnIdle { player.progress.value = Progress(1_000, 60_000, 5_000) }

        val bar = tv.bounds("bar")
        assertTrue(runCatching { tv.drawn(bar) { it.isAbout(CathodeColor.markPromotion) || it.isAbout(CathodeColor.markBookend) } }.isFailure)
    }

    @Test
    fun `before the length is known the bar is empty and has no length`() {
        player.progress.value = Progress()
        show { }
        pressOk()

        assertTrue(runCatching { tv.drawn(tv.bounds("bar")) { it.isAbout(SysColor.primary) } }.isFailure)
        assertGone("length")
    }

    @Test
    fun `a live stream's bar is full, with LIVE in place of the length`() {
        player.state.value = PlayerSamples.live
        player.progress.value = PlayerSamples.liveProgress.copy(positionMs = PlayerSamples.liveProgress.durationMs - 15_000)
        show { }
        pressOk()

        val bar = tv.bounds("bar")
        assertEquals(bar.right, tv.drawn(bar) { it.isAbout(SysColor.primary) }.right, 1f)
        assertNear(Rect(1740f, 836f, 1824f, 876f), tv.bounds("length"), px = 2f)
        assertNear(Rect(235f, 828f, 1685f, 884f), bar, px = 2f)
    }

    @Test
    fun `the picture keeps its shape, in the middle`() {
        show()
        val shapes = mapOf(
            16f / 9 to Rect(0f, 0f, 1920f, 1080f),
            4f / 3 to Rect(240f, 0f, 1680f, 1080f),
            9f / 16 to Rect(656.25f, 0f, 1263.75f, 1080f),
            2.39f to Rect(0f, 138.3f, 1920f, 941.7f),
        )
        for ((aspect, place) in shapes) {
            change { it.copy(aspect = aspect) }
            assertNear(place, tv.bounds("video"))
        }
    }

    @Test
    fun `the controls are drawing 11`() {
        player.state.value = player.state.value.copy(segments = PlayerSamples.segments)
        showPicture("aurora-lake")
        pressOk()
        tv.savePicture("controls-marked")
    }

    @Test
    fun `a live stream is drawing 12`() {
        player.state.value = PlayerSamples.live
        player.progress.value = PlayerSamples.liveProgress
        showPicture("beach-noon-cam")
        pressOk()
        goTo("channel button")
        tv.savePicture("live-controls")
    }
}
