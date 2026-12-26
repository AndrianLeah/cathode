package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import io.github.andrianleah.cathode.core.testing.TvRule
import io.github.andrianleah.cathode.core.testing.get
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

        assertEquals(Rect(0f, 0f, 1920f, 280f), tv.bounds("top"))
        assertEquals(Rect(0f, 640f, 1920f, 1080f), tv.bounds("controls"))
        // How light it is at a height, from the stops in docs/design-system.md.
        val screen = tv.screen()
        val top = listOf(0f to 0.09f, 126f to 0.27f, 157f to 0.39f, 210f to 0.71f, 279f to 1f)
        val bottom = listOf(641f to 1f, 728f to 0.69f, 776f to 0.5f, 842f to 0.22f, 904f to 0.13f, 1079f to 0.05f)
        (top + bottom).forEach { (y, expected) ->
            assertEquals(expected, screen[Offset(10f, y)].red, 0.03f, "at $y")
        }
    }

    @Test
    fun `a scrim is as tall as its place asks`() {
        tv.show { Box { ScrimPlace.entries.forEach { VideoScrim(it, Modifier.testTag(it.name)) } } }

        assertEquals(listOf(280f, 440f, 600f, 930f, 800f), ScrimPlace.entries.map { tv.bounds(it.name).height })
    }
}
