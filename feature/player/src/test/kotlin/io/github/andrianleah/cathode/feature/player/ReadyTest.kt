package io.github.andrianleah.cathode.feature.player

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.onAllNodesWithTag
import kotlinx.coroutines.flow.update
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** Made only when called for, the controls would hold their first frame for a tenth of a second on the Shield. */
class ReadyTest : PlayerScreenTest() {
    private fun made(tag: String): List<SemanticsNode> =
        tv.compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes()

    private fun position() = made("position").single().config.getOrNull(SemanticsProperties.Text).toString()

    @Test
    fun `the controls are ready before they are called for, and nobody finds them`() {
        show()
        assertVideo()
        assertGone("card 0 0")
        assertHasFocus()
        val parts = listOf("video title", "bar", "previous", "play", "settings", "card 0 0")
        val ready = parts.map { made(it).single().id }

        pressOk()
        assertControls()
        assertEquals(ready, parts.map { made(it).single().id })

        tv.back()
        assertVideo()
        assertEquals(ready, parts.map { made(it).single().id })
    }

    @Test
    fun `they are made once the video shows, not while it is waited for`() {
        change { it.copy(hasPicture = false) }
        show()
        later(5_000)
        assertEquals(0, made("play").size)

        change { it.copy(hasPicture = true) }
        later(500)
        assertEquals(0, made("play").size)
        later(600)
        assertEquals(1, made("play").size)
    }

    @Test
    fun `called for before that, they come all the same`() {
        change { it.copy(hasPicture = false) }
        show()
        pressOk()
        assertControls()
    }

    @Test
    fun `while they are only ready the time goes by unheard, and they come with the right one`() {
        show()
        val before = position()
        tv.compose.runOnIdle { player.progress.update { it.copy(positionMs = it.positionMs + 60_000) } }
        assertEquals(before, position())

        pressOk()
        assertNotEquals(before, position())
    }

    @Test
    fun `aiming from the video, the bar stands in its place at once`() {
        show()
        tv.compose.mainClock.autoAdvance = false
        tv.press(Key.DirectionRight)
        repeat(3) { tv.compose.mainClock.advanceTimeByFrame() }

        repeat(20) {
            assertEquals(924f, tv.bounds("bar").top, 0.5f)
            tv.compose.mainClock.advanceTimeByFrame()
        }
    }

    @Test
    fun `gone with the controls, Up next starts again from its first card`() {
        show()
        pressOk()
        tv.press(Key.DirectionDown)
        tv.press(Key.DirectionRight, times = 2)
        assertFocused("card 0 2")
        repeat(2) { tv.back() }
        assertVideo()
        assertHasFocus()

        pressOk()
        assertControls()
        tv.press(Key.DirectionDown)
        assertFocused("card 0 0")
    }
}
