package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import io.github.andrianleah.cathode.core.testing.TvRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class VideoScrimTest {
    @get:Rule val tv = TvRule()

    @Test
    fun `black fades into the video by what stands on it`() {
        tv.show {
            Box(Modifier.fillMaxSize().background(Color.White)) {
                VideoScrim(ScrimPlace.Top, Modifier.testTag("top"))
                VideoScrim(ScrimPlace.Controls, Modifier.align(Alignment.BottomStart).testTag("controls"))
            }
        }

        assertEquals(Rect(0f, 0f, 1920f, 400f), tv.bounds("top"))
        assertEquals(Rect(0f, 440f, 1920f, 1080f), tv.bounds("controls"))
        // How light it is at a height, from the stops in docs/design-system.md.
        fun light(y: Float) = (0..255).first { level ->
            runCatching { tv.drawn(Rect(10f, y, 11f, y + 1)) { (it.red * 255).toInt() <= level } }.isSuccess
        } / 255f
        listOf(0f to 0f, 180f to 0.22f, 300f to 0.70f, 1079f to 0f, 760f to 0.08f, 568f to 0.58f).forEach { (y, expected) ->
            assertEquals(expected, light(y), 0.03f, "at $y")
        }
    }

    @Test
    fun `a scrim is as tall as its place asks`() {
        tv.show { Box { ScrimPlace.entries.forEach { VideoScrim(it, Modifier.testTag(it.name)) } } }

        assertEquals(listOf(400f, 640f, 800f, 960f), ScrimPlace.entries.map { tv.bounds(it.name).height })
    }
}
