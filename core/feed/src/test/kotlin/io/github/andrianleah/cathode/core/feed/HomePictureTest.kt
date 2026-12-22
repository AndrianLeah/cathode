package io.github.andrianleah.cathode.core.feed

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.model.VideoRow
import io.github.andrianleah.cathode.core.testing.Samples
import io.github.andrianleah.cathode.core.testing.TvRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The drawings' pages with the drawings' videos, saved for scripts/compare-pictures.py; the rail is not theirs. */
@RunWith(RobolectricTestRunner::class)
class HomePictureTest {
    @get:Rule val tv = TvRule()

    /** Shows [rows] with the focus on the second card, once that has its picture's tone. */
    private fun show(rows: List<VideoRow>) {
        tv.show { CathodeTheme { VideoRows(rows, rememberRowsState(), onOpen = {}, onNearEnd = {}) } }
        tv.press(Key.DirectionRight)
        val tone = Rect(701f, 400f, 710f, 420f)
        tv.compose.waitUntil(10_000) { runCatching { tv.drawn(tone) { it != SysColor.surfaceContainer } }.isSuccess }
        tv.compose.waitForIdle()
    }

    @Test
    fun `Home is drawing 01, and 41 of its focus`() {
        show(Samples.home)
        tv.savePicture("01-home-default")
        tv.savePicture("41-focus-home")
    }

    @Test
    fun `Live is drawing 25`() {
        show(Samples.live)
        tv.savePicture("25-live")
    }
}
