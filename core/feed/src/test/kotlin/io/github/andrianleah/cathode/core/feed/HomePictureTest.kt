package io.github.andrianleah.cathode.core.feed

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import io.github.andrianleah.cathode.core.designsystem.component.CardSize
import io.github.andrianleah.cathode.core.designsystem.component.Rail
import io.github.andrianleah.cathode.core.designsystem.component.RailItem
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.model.VideoRow
import io.github.andrianleah.cathode.core.testing.RailSamples
import io.github.andrianleah.cathode.core.testing.Samples
import io.github.andrianleah.cathode.core.testing.TvRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The drawings' pages with the drawings' videos, saved for scripts/compare-pictures.py. "Sign in" stands where the
 * drawings have an account.
 */
@RunWith(RobolectricTestRunner::class)
class HomePictureTest {
    @get:Rule val tv = TvRule()

    private var railOpen by mutableStateOf(false)

    /** Shows [rows] with the focus on the second card, once that has its picture's tone. */
    private fun show(
        rows: List<VideoRow>,
        section: Int,
        items: List<RailItem> = RailSamples.english,
        size: CardSize = CardSize.Default,
        tone: Rect = Rect(701f, 400f, 710f, 420f),
    ) {
        tv.show {
            CathodeTheme {
                VideoRows(rows, rememberRowsState(), onOpen = {}, onNearEnd = {}, size = size)
                Rail(items, section, railOpen, onSelect = {})
            }
        }
        tv.press(Key.DirectionRight)
        tv.waitForTone(tone)
    }

    @Test
    fun `Home is drawings 01 and 02, and 41 and 42 of its focus`() {
        show(Samples.home, section = 2)
        tv.savePicture("01-home-default")
        tv.savePicture("41-focus-home")

        railOpen = true
        tv.savePicture("02-home-rail-open")
        tv.savePicture("42-focus-home-with-the-rail-open")
    }

    @Test
    fun `Home with Compact cards is drawing 04`() {
        show(Samples.compactHome, section = 2, size = CardSize.Compact, tone = Rect(545f, 340f, 554f, 360f))
        tv.savePicture("04-home-compact-cards")
    }

    @Test
    fun `the open rail in German is drawing 40`() {
        show(Samples.home, section = 2, RailSamples.german)
        railOpen = true
        tv.savePicture("40-long-words-german")
    }

    @Test
    fun `Live is drawing 25`() {
        show(Samples.live, section = 4)
        tv.savePicture("25-live")
    }
}
