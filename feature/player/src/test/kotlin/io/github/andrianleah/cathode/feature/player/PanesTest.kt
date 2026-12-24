package io.github.andrianleah.cathode.feature.player

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onNodeWithText
import io.github.andrianleah.cathode.core.model.PlayerState
import io.github.andrianleah.cathode.core.model.Quality
import io.github.andrianleah.cathode.core.model.Track
import io.github.andrianleah.cathode.core.model.Tracks
import io.github.andrianleah.cathode.core.testing.PlayerSamples
import kotlin.test.assertEquals
import org.junit.Test
import java.util.Locale

class PanesTest : PlayerScreenTest() {
    private fun option(label: String) = tv.compose.onNode(hasText(label) and isSelectable())

    private fun assertOn(label: String) = option(label).assertIsFocused().let { }

    private fun top(text: String): Float = tv.compose.onNodeWithText(text).fetchSemanticsNode().positionInRoot.y

    private fun place(label: String): Rect = option(label).fetchSemanticsNode().run {
        Rect(positionInRoot, Offset(positionInRoot.x + size.width, positionInRoot.y + size.height))
    }

    // Settings

    @Test
    fun `settings stand where drawing 16 has them, on what the player has`() {
        show()
        openSettings()

        assertPane("settings pane")
        assertGone("caption")
        assertEquals(Offset(1136f, 96f), tv.compose.onNodeWithText("Settings").fetchSemanticsNode().positionInRoot)
        assertEquals(listOf(216f, 408f, 600f), listOf("Quality", "Speed", "Audio track").map(::top))
        assertEquals(listOf(1136f, 272f), place("Auto (2160p)").run { listOf(left, top) })
        listOf("Auto (2160p)", "Normal", "English").forEach { option(it).assertIsSelected() }
        listOf("1440p", "1080p", "0.75×", "1.25×", "1.5×", "2×", "Italian", "German").forEach { option(it).assertExists() }
        assertOn("Auto (2160p)")
    }

    @Test
    fun `Left and Right go from value to value, Up and Down from setting to setting, and OK chooses`() {
        show()
        openSettings()
        tv.press(Key.DirectionRight, times = 2)
        pressOk()
        assertOn("1080p")
        assertCalls("setQuality 1080")

        change { it.copy(quality = it.quality.copy(chosen = 1080)) }
        option("1080p").assertIsSelected()
        tv.press(Key.DirectionLeft, times = 2)
        pressOk()
        tv.press(Key.DirectionDown)
        assertOn("Normal")
        tv.press(Key.DirectionRight)
        pressOk()
        tv.press(Key.DirectionDown)
        assertOn("English")
        tv.press(Key.DirectionRight)
        pressOk()

        assertCalls("setQuality null", "setSpeed 1.25", "setAudio it")
        assertPane("settings pane")
        later(10_000)
        assertPane("settings pane")
    }

    @Test
    fun `a setting with one value is not there`() {
        val english = Track("en", "English")
        player.state.value = player.state.value.copy(audio = Tracks(listOf(english), english), quality = Quality(auto = 480))
        show()
        openSettings()

        assertEquals(216f, top("Speed"))
        listOf("Quality", "Audio track").forEach { tv.compose.onAllNodes(hasText(it)).assertCountEquals(0) }
        assertOn("Normal")
    }

    @Test
    fun `a speed is written as Cathode's language writes numbers`() {
        speaks = Locale.ITALIAN
        show()
        openSettings()

        listOf("0,75×", "1,25×", "2×").forEach { option(it).assertExists() }
    }

    @Test
    fun `a speed that is none of these is there too`() {
        player.state.value = player.state.value.copy(speed = 1.75f)
        show()
        openSettings()
        tv.press(Key.DirectionDown)

        option("1.75×").assertIsSelected()
        assertOn("1.75×")
        tv.press(Key.DirectionRight)
        assertOn("2×")
    }

    @Test
    fun `the video changes, and the pane stays with the focus on the nearest setting`() {
        show()
        openSettings()
        tv.press(Key.DirectionDown, times = 2)
        assertOn("English")

        change { PlayerState(video = PlayerSamples.upNext.cards[0]) }
        assertThere("settings pane")
        assertOn("Normal")

        change { it.copy(quality = Quality(1080, listOf(720, 480)), audio = PlayerSamples.video.audio) }
        assertOn("Normal")
        tv.press(Key.DirectionUp)
        assertOn("Auto (1080p)")
        assertHasFocus()
    }

    @Test
    fun `the remote's own keys seek from a pane, and OK comes back to it`() {
        show()
        openSettings()
        tv.press(Key.MediaFastForward)
        assertSeeking()
        assertGone("settings pane")
        pressOk()

        assertPane("settings pane")
        assertCalls("seekTo 764000")
    }

    @Test
    fun `it comes back too when nobody presses OK`() {
        show()
        openSettings()
        tv.press(Key.MediaFastForward)
        later(1_000)

        assertPane("settings pane")
        assertCalls("seekTo 764000")
    }

    // Captions

    @Test
    fun `captions stand where drawing 18 has them, from Off on`() {
        show()
        openCaptions()

        assertPane("captions pane")
        assertEquals(Offset(1136f, 96f), tv.compose.onNodeWithText("Captions").fetchSemanticsNode().positionInRoot)
        val options = listOf("Off", "English", "English (automatic)", "Italian", "German")
        assertEquals(listOf(216f, 304f, 392f, 480f, 568f), options.map { place(it).top })
        option("Off").assertIsSelected()
        assertOn("Off")

        tv.press(Key.DirectionDown, times = 2)
        pressOk()
        assertCalls("setCaptions en-auto")
        tv.press(Key.DirectionUp, times = 2)
        pressOk()
        assertCalls("setCaptions null")

        tv.back()
        assertControls("captions")
    }

    @Test
    fun `they open on the chosen one`() {
        change { it.copy(captions = it.captions.copy(chosen = it.captions.all[2])) }
        show()
        openCaptions()

        assertOn("Italian")
        option("Italian").assertIsSelected()
    }

    @Test
    fun `the next video's captions take their place, with the focus on the chosen one`() {
        show()
        openCaptions()
        tv.press(Key.DirectionDown, times = 4)
        assertOn("German")

        change { PlayerState(video = PlayerSamples.upNext.cards[0]) }
        assertOn("Off")
        val french = Track("fr", "French")
        change { it.copy(captions = Tracks(listOf(Track("de", "German"), french), french)) }

        assertOn("French")
        assertThere("captions pane")
    }

    // Beside the drawings

    @Test
    fun `settings are drawing 16`() {
        showPicture("aurora-lake")
        openSettings()
        tv.savePicture("settings")
    }

    @Test
    fun `captions are drawing 18`() {
        val english = PlayerSamples.video.captions.all[0]
        player.state.value = player.state.value.copy(captions = PlayerSamples.video.captions.copy(chosen = english))
        player.caption.value = "And that is when the whole sky began to move."
        showPicture("aurora-lake")
        openCaptions()
        tv.savePicture("captions")
    }
}
