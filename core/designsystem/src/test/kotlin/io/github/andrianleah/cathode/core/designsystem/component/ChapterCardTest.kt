package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.testing.TvRule
import io.github.andrianleah.cathode.core.testing.assertNear
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class ChapterCardTest {
    @get:Rule val tv = TvRule()

    private val current = mutableFloatStateOf(0f)
    private var composed = 0

    private fun show() = tv.show {
        CathodeTheme {
            composed++
            ChapterCard("The first lights", 298_000, { Box(it.background(Color.Green).testTag("green")) }, { current.floatValue })
        }
    }

    private fun picture() = tv.drawn(Rect(0f, 0f, 600f, 300f)) { it == Color.Green }

    private fun become(value: Float) {
        current.floatValue = value
        tv.compose.waitForIdle()
    }

    @Test
    fun `at rest it is as large as a small card`() {
        show()

        assertNear(Rect(0f, 0f, 380f, 214f), picture())
        val words = tv.drawn(Rect(0f, 214f, 600f, 400f)) { it == SysColor.onSurfaceVariant }
        assertEquals(230f + 20f, words.top + (28f * 0.7f) / 2, 6f) // The name's line is 40 tall, from 230.
        assertEquals(230f to 270f, tv.bounds("title", inside = "at rest").run { top to bottom })
        assertEquals(270f to 302f, tv.bounds("start", inside = "at rest").run { top to bottom })
    }

    @Test
    fun `the one you are in is larger, its name emphasized`() {
        show()
        become(1f)

        assertNear(Rect(0f, 0f, 460f, 259f), picture())
        assertEquals(275f to 315f, tv.bounds("title", inside = "current").run { top to bottom })
        assertEquals(315f to 355f, tv.bounds("start", inside = "current").run { top to bottom })
        tv.drawn(tv.bounds("title", inside = "current")) { it == SysColor.onSurface }
    }

    @Test
    fun `growing composes nothing`() {
        show()
        become(0.5f)
        val before = composed

        become(0.6f)
        become(0.9f)

        assertEquals(before, composed)
    }
}
