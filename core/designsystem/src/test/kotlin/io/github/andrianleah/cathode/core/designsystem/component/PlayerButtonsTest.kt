package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import io.github.andrianleah.cathode.core.designsystem.R
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.designsystem.token.CathodeColor
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.testing.TvRule
import io.github.andrianleah.cathode.core.testing.assertNear
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** The player's buttons over a video of one colour, in px of the drawings. */
@RunWith(RobolectricTestRunner::class)
class PlayerButtonsTest {
    @get:Rule val tv = TvRule()

    private val video = Color(0xFF203040)
    private val white = { colour: Color -> colour == SysColor.inverseSurface }
    private val dark = { colour: Color -> colour == SysColor.inverseOnSurface }
    private var clicks = 0

    private fun show(buttons: @Composable RowScope.() -> Unit) = tv.show {
        CathodeTheme {
            Box(Modifier.fillMaxSize().background(video)) {
                Row(Modifier.offset(100.dp, 100.dp), Arrangement.spacedBy(20.dp), content = buttons)
            }
        }
    }

    @Composable
    private fun Captions(modifier: Modifier = Modifier, size: IconButtonSize = IconButtonSize.Small, enabled: Boolean = true) =
        IconButton(R.drawable.symbol_closed_caption, "Captions", { clicks++ }, modifier.testTag("captions"), size, enabled)

    private fun focus(tag: String) {
        tv.compose.onNodeWithTag(tag).requestFocus()
        tv.compose.waitForIdle()
    }

    @Test
    fun `an icon button is its icon alone until the focus is on it, then a white circle`() {
        show {
            Captions()
            Box(Modifier) { PlayButton(playing = true, "Pause", {}, Modifier.testTag("play")) }
        }
        focus("play")
        val captions = tv.bounds("captions")

        assertEquals(Rect(200f, 200f, 280f, 280f), captions)
        val glyph = tv.drawn(captions) { it != video }
        assertEquals(captions.center.x, glyph.center.x, 1f)
        assertEquals(40f, glyph.width, 5f) // The icon is 48, its drawing a little less.

        focus("captions")

        assertNear(captions, tv.drawn(captions, white))
        assertEquals(video, tv.at(captions.topLeft + Offset(8f, 8f)))
        assertEquals(40f, tv.drawn(captions, dark).width, 5f)
        tv.compose.onNodeWithTag("captions").assertContentDescriptionEquals("Captions")
    }

    @Test
    fun `the medium one is larger, and so is its icon`() {
        show { IconButton(R.drawable.symbol_skip_next_filled, "Next", {}, Modifier.testTag("next"), IconButtonSize.Medium) }

        assertEquals(Rect(200f, 200f, 312f, 312f), tv.bounds("next"))
        focus("next")
        assertEquals(32f, tv.drawn(tv.bounds("next"), dark).height, 2f) // Half the icon's 64, as Material draws it.
    }

    @Test
    fun `disabled, it is dimmed and the focus passes over it`() {
        show {
            PlayButton(playing = false, "Play", {}, Modifier.testTag("play"))
            Captions(enabled = false)
            IconButton(R.drawable.symbol_settings, "Settings", {}, Modifier.testTag("settings"))
        }
        focus("play")
        val dimmed = CathodeColor.onVideo.copy(alpha = 0.38f).over(video)

        val brightest = tv.brightest(tv.bounds("captions"))
        assertEquals(dimmed.red, brightest.red, 0.02f)
        assertEquals(1f, tv.brightest(tv.bounds("settings")).red, 0.02f)
        tv.compose.onNodeWithTag("captions").assertIsNotEnabled()

        tv.press(Key.DirectionRight)
        tv.compose.onNodeWithTag("settings").assertIsFocused()
    }

    @Test
    fun `play is a cookie of twelve, white with the focus`() {
        show {
            PlayButton(playing = false, "Play", {}, Modifier.testTag("play"))
            Captions()
        }
        focus("captions")
        val play = tv.bounds("play")
        assertEquals(Rect(200f, 200f, 360f, 360f), play)
        val glass = CathodeColor.videoButton.over(video)
        assertNear(play, tv.drawn(play) { it.near(glass) })

        focus("play")
        assertNear(play, tv.drawn(play, white))
        // Twelve lobes: one every 30°, with 93 % of its reach between two.
        repeat(12) { lobe ->
            assertEquals(SysColor.inverseSurface, tv.at(play.along(30f * lobe, 0.96f)), "lobe $lobe")
            assertEquals(video, tv.at(play.along(30f * lobe + 15f, 0.96f)), "between lobe $lobe and the next")
            assertEquals(SysColor.inverseSurface, tv.at(play.along(30f * lobe + 15f, 0.90f)), "under them")
        }
    }

    @Test
    fun `its lobes deepen while OK is down`() {
        show { PlayButton(playing = false, "Play", { clicks++ }, Modifier.testTag("play")) }
        focus("play")
        val play = tv.bounds("play")

        tv.compose.onRoot().performKeyInput { keyDown(Key.DirectionCenter) }
        tv.compose.waitForIdle()
        assertEquals(video, tv.at(play.along(15f, 0.89f)))
        assertEquals(SysColor.inverseSurface, tv.at(play.along(15f, 0.83f)))
        assertEquals(SysColor.inverseSurface, tv.at(play.along(0f, 0.96f)))

        tv.compose.onRoot().performKeyInput { keyUp(Key.DirectionCenter) }
        tv.compose.waitForIdle()
        assertEquals(SysColor.inverseSurface, tv.at(play.along(15f, 0.90f)))
        assertEquals(1, clicks)
    }

    @Test
    fun `it says what OK will do`() {
        var playing by mutableStateOf(true)
        show { PlayButton(playing, if (playing) "Pause" else "Play", {}, Modifier.testTag("play")) }
        focus("play")
        val middle = tv.bounds("play").run { Rect(center.x - 2, center.y - 2, center.x + 2, center.y + 2) }

        // Between the two bars of pause it is white; the arrow of play fills its middle.
        assertFailsWith<IllegalStateException> { tv.drawn(middle, dark) }
        tv.compose.onNodeWithTag("play").assertContentDescriptionEquals("Pause")
        playing = false
        assertEquals(middle, tv.drawn(middle, dark))
        tv.compose.onNodeWithTag("play").assertContentDescriptionEquals("Play")
    }

    @Test
    fun `a pill holds its icon and its label`() {
        show { PillButton(R.drawable.symbol_fast_forward_filled, "Skip sponsor", { clicks++ }, Modifier.testTag("skip")) }
        focus("skip")
        val skip = tv.bounds("skip")

        assertEquals(112f, skip.height)
        assertEquals(353f, skip.width, 6f)
        assertNear(skip, tv.drawn(skip, white))
        assertEquals(SysColor.inverseSurface, tv.at(Offset(skip.left + 20, skip.top + 20)))
        assertEquals(video, tv.at(Offset(skip.left + 12, skip.top + 12)))
        assertEquals(skip.right - 48f, tv.drawn(skip, dark).right, 4f)
        tv.compose.onNodeWithText("Skip sponsor", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `OK held is one press`() {
        show { Captions() }
        focus("captions")

        tv.hold(Key.DirectionCenter, ms = 1000)

        tv.compose.runOnIdle { assertEquals(1, clicks) }
    }
}

private fun TvRule.at(point: Offset): Color = compose.onRoot().captureToImage().toPixelMap()[point.x.toInt(), point.y.toInt()]

private fun TvRule.brightest(within: Rect): Color {
    val screen = compose.onRoot().captureToImage().toPixelMap()
    return (within.top.toInt() until within.bottom.toInt())
        .flatMap { y -> (within.left.toInt() until within.right.toInt()).map { x -> screen[x, y] } }.maxBy { it.red }
}

/** The point at [degrees] clockwise from the top, at [reach] of the way from the middle to the edge. */
private fun Rect.along(degrees: Float, reach: Float): Offset {
    val angle = Math.toRadians(degrees.toDouble())
    return center + Offset((sin(angle) * width / 2 * reach).toFloat(), (-cos(angle) * height / 2 * reach).toFloat())
}

private fun Color.over(ground: Color) = Color(
    red * alpha + ground.red * (1 - alpha), green * alpha + ground.green * (1 - alpha), blue * alpha + ground.blue * (1 - alpha),
)

private fun Color.near(other: Color) =
    kotlin.math.abs(red - other.red) < 0.01f && kotlin.math.abs(green - other.green) < 0.01f && kotlin.math.abs(blue - other.blue) < 0.01f
