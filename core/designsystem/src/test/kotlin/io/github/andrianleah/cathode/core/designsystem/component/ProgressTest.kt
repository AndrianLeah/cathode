package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.testing.TvRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class ProgressTest {
    @get:Rule val tv = TvRule()

    @Test
    fun `the bar is red up to what was watched, then a gap, then the track`() {
        tv.show { CathodeTheme { WatchedBar(0.35f, Modifier.width(248.dp).testTag("bar")) } }

        val bar = tv.bounds("bar")
        assertEquals(Rect(0f, 0f, 496f, 8f), bar)
        assertEquals(174f, tv.drawn(bar) { it == SysColor.primary }.right, 1f)
        val track = tv.drawn(bar) { it.red > 0.2f && it.red == it.green }
        assertEquals(182f, track.left, 1f)
        assertEquals(496f, track.right, 1f)
    }

    @Test
    fun `the bar is whole at the end and never outgrows itself`() {
        tv.show { CathodeTheme { WatchedBar(1f, Modifier.width(248.dp).testTag("bar")) } }

        assertEquals(496f, tv.drawn(tv.bounds("bar")) { it == SysColor.primary }.right, 1f)
    }

    @Test
    fun `the wave is as tall as drawn and stands still`() {
        tv.show { CathodeTheme { Box(Modifier.width(272.dp).testTag("wave")) { WatchedWave(0.7f) } } }

        val wave = tv.bounds("wave")
        assertEquals(Rect(0f, 0f, 544f, 20f), wave)
        val before = tv.drawn(wave) { it == SysColor.primary }
        assertEquals(18f, before.height, 2f)
        assertEquals(381f, before.right, 4f) // Material adds half its round end.
        tv.compose.mainClock.advanceTimeBy(1_000)
        assertEquals(before, tv.drawn(wave) { it == SysColor.primary })
    }

    @Test
    fun `the wave lies flat at its two ends, as Material's does`() {
        tv.show { CathodeTheme { Box(Modifier.width(272.dp).testTag("wave")) { WatchedWave(0.05f) } } }

        assertEquals(8f, tv.drawn(tv.bounds("wave")) { it == SysColor.primary }.height, 1f)
    }
}
