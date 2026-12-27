package io.github.andrianleah.cathode.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import io.github.andrianleah.cathode.core.model.Phase
import io.github.andrianleah.cathode.core.model.PlayerState
import io.github.andrianleah.cathode.core.testing.PlayerSamples
import io.github.andrianleah.cathode.core.testing.assertNear
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

class StageTest : PlayerScreenTest() {
    private val stage = Rect(64f, 96f, 1072f, 663f)
    private val screen = Rect(0f, 0f, 1920f, 1080f)

    private fun at(x: Float, y: Float) = tv.colorAt(Offset(x, y))

    private fun showGreen() = show { Box(it.background(Color.Green)) }

    @Test
    fun `a pane opens, and the video steps aside with its title and its bar under it`() {
        showGreen()
        assertNear(screen, tv.bounds("video"))
        openSettings()

        assertNear(stage, tv.bounds("video"))
        assertNear(stage, tv.drawn(screen) { it == Color.Green })
        assertEquals(listOf(64f, 687f), tv.bounds("video title").run { listOf(left, top) })
        assertEquals(listOf(64f, 755f), tv.bounds("video details").run { listOf(left, top) })
        assertEquals(listOf(64f, 819f, 1072f), tv.bounds("bar").run { listOf(left, top, right) })

        tv.back()
        assertNear(screen, tv.bounds("video"))
        assertControls("settings")
    }

    @Test
    @Config(sdk = [28])
    fun `made out of one that was never measured it stands on Android 9, too`() {
        tv.showMadeOutOf("before", then = "now") {
            Stage<String>(null, aspect = 16f / 9, { video -> Box(video.testTag(it)) }, over = {}, caption = {}, under = {}, pane = {})
        }
        assertNear(screen, tv.bounds("now"))
    }

    @Test
    fun `its corners are round there, and only there`() {
        showGreen()
        assertEquals(Color.Green, at(1f, 1f))
        openSettings()

        listOf(66f to 98f, 1069f to 98f, 66f to 660f, 1069f to 660f).forEach { (x, y) -> assertEquals(Color.Black, at(x, y)) }
        // The corner of a square inside a circle of 56.
        listOf(82f to 114f, 1053f to 114f, 82f to 644f, 1053f to 644f).forEach { (x, y) -> assertEquals(Color.Green, at(x, y)) }
        assertEquals(Color.Black, at(75f, 107f))
    }

    @Test
    fun `half way it is between the two, and it is neither composed nor measured again`() {
        var composed = 0
        var measured = 0
        show {
            composed++
            Box(it.layout { measurable, constraints ->
                measured++
                measurable.measure(constraints).run { layout(width, height) { place(0, 0) } }
            })
        }
        pressOk()
        tv.press(Key.DirectionRight, times = 3)
        val before = composed to measured
        tv.compose.mainClock.autoAdvance = false
        pressOk()
        val widths = List(60) {
            tv.compose.mainClock.advanceTimeByFrame()
            tv.bounds("video").width
        }

        assertTrue(widths.count { it > 1_050f && it < 1_880f } > 5, "$widths")
        assertTrue(widths.zipWithNext().all { (last, next) -> last - next < 150f }, "$widths")
        assertEquals(before, composed to measured)
    }

    @Test
    fun `a video of another shape keeps it, inside the same place`() {
        player.state.value = player.state.value.copy(aspect = 4f / 3f)
        showGreen()
        assertNear(Rect(240f, 0f, 1680f, 1080f), tv.bounds("video"))
        openSettings()

        assertNear(Rect(190f, 96f, 946f, 663f), tv.bounds("video"))
        assertEquals(Color.Black, at(192f, 98f))
        assertEquals(Color.Green, at(208f, 114f))
    }

    @Test
    fun `a surface goes by whole pixels, and what it has past the video's edge does not show beside the corners`() {
        player.state.value = player.state.value.copy(aspect = 9f / 16f)
        show { Box(it.drawBehind { drawRect(Color.Green, Offset(-0.75f, 0f), Size(size.width + 1.5f, size.height)) }) }
        openSettings()

        val video = tv.bounds("video")
        assertEquals(408.5f, video.left, 0.2f)
        listOf(100f, 655f).forEach { y ->
            (-3..3).flatMap { listOf(video.left + it, video.right + it) }.forEach { x -> assertEquals(0f, at(x, y).green, 0.05f, "$x, $y") }
        }
    }

    @Test
    fun `until a new video shows a picture its place is black, not the last picture of the one before`() {
        showGreen()
        change { PlayerState(video = PlayerSamples.upNext.cards[0], aspect = 9f / 16f) }
        assertNear(Rect(656.25f, 0f, 1263.75f, 1080f), tv.bounds("video"))
        assertEquals(Color.Black, at(700f, 100f))

        change { it.copy(phase = Phase.Playing, hasPicture = true) }
        assertEquals(Color.Green, at(700f, 100f))
    }

    @Test
    fun `while the network is waited for, it says so on the video`() {
        show()
        openSettings()
        change { it.copy(phase = Phase.Loading) }
        tv.compose.mainClock.autoAdvance = false
        tv.compose.mainClock.advanceTimeBy(1_500)

        val loading = tv.bounds("loading")
        assertEquals(stage.center.x, loading.center.x, 2f)
        assertEquals(stage.center.y, loading.center.y, 2f)
    }
}
