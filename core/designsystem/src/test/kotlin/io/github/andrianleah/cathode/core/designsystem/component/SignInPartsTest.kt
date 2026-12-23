package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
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

/** The steps of drawing 26 from where it has the first, in its px. */
@RunWith(RobolectricTestRunner::class)
class SignInPartsTest {
    @get:Rule val tv = TvRule()

    @Test
    fun `a step's number and its words stand on one line, and what waits turns beside its words`() {
        tv.compose.mainClock.autoAdvance = false
        tv.show {
            CathodeTheme {
                Column(Modifier.offset(88.dp, 128.dp).width(440.dp), Arrangement.spacedBy(12.dp)) {
                    Step(1, "Scan the QR code with your phone, or open service.example/activate", Modifier.testTag("one"))
                    Step(2, "Enter this code", Modifier.testTag("two"))
                    WaitingLine("Waiting for your phone", Modifier.testTag("waiting"))
                }
            }
        }
        tv.compose.mainClock.advanceTimeByFrame()

        fun drawn(area: Rect, color: Color) = tv.drawn(area) { it == color }
        val number = drawn(Rect(176f, 256f, 230f, 360f), SysColor.onSurfaceVariant)
        val words = drawn(Rect(230f, 256f, 1056f, 316f), SysColor.onSurface)
        assertNear(Rect(177f, 272f, 190f, 304f), number, 2f)
        assertEquals(241f, words.left, 2f)
        assertEquals(282f, words.top, 2f)
        assertEquals(256f to 360f, tv.bounds("one").run { top to bottom })
        assertEquals(384f to 448f, tv.bounds("two").run { top to bottom })

        assertEquals(Rect(176f, 472f, 272f, 568f), tv.bounds("loading"))
        val waiting = drawn(Rect(272f, 472f, 1056f, 568f), SysColor.onSurfaceVariant)
        assertEquals(289f, waiting.left, 2f)
        assertEquals(520f, waiting.center.y, 6f)
    }
}
