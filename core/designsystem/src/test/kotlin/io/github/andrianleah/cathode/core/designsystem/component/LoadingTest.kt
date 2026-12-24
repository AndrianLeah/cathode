package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.testing.TvRule
import io.github.andrianleah.cathode.core.testing.assertNear
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals

/** The shapes of the drawings 02 and 12 of casting and updates, where they have them, in their px. */
@RunWith(RobolectricTestRunner::class)
class LoadingTest {
    @get:Rule val tv = TvRule()

    @Test
    fun `where a line of text is on its way a small shape stands before the words, which are where that line will be`() {
        tv.compose.mainClock.autoAdvance = false
        tv.show { CathodeTheme { LoadingLine("Looking for a new version", Modifier.offset(568.dp, 76.dp).testTag("line")) } }
        tv.compose.mainClock.advanceTimeByFrame()

        assertEquals(152f to 192f, tv.bounds("line").run { top to bottom })
        assertEquals(Rect(1136f, 148f, 1184f, 196f), tv.bounds("loading"))
        assertNear(Rect(1142f, 154f, 1178f, 190f), tv.drawn(Rect(1130f, 140f, 1190f, 204f)) { it == SysColor.primary }, 3f)
        assertNear(Rect(1202f, 161f, 1532f, 188f), tv.drawn(Rect(1190f, 140f, 1900f, 204f)) { it != Color.Black }, 3f)
    }

    @Test
    fun `in the place of a line less tall than it is it stands past that, as much above as below`() {
        tv.compose.mainClock.autoAdvance = false
        tv.show { CathodeTheme { Box(Modifier.offset(600.dp, 272.dp).height(44.dp), Alignment.CenterStart) { LoadingShape() } } }
        tv.compose.mainClock.advanceTimeByFrame()

        assertEquals(Rect(1200f, 540f, 1296f, 636f), tv.bounds("loading"))
        assertNear(Rect(1212f, 551f, 1284f, 625f), tv.drawn(Rect(1200f, 530f, 1300f, 650f)) { it == SysColor.primary }, 8f) // It morphs.
    }
}
