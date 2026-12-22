package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.model.Badge
import io.github.andrianleah.cathode.core.testing.TvRule
import io.github.andrianleah.cathode.core.testing.assertNear
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class RowTitleTest {
    @get:Rule val tv = TvRule()

    @Test
    fun `a title grows from the same corner, in a place that keeps its height`() {
        tv.show {
            CathodeTheme {
                Column {
                    RowTitle("Continue watching", active = true, Modifier.testTag("on"))
                    RowTitle("Continue watching", active = false, Modifier.testTag("off"))
                }
            }
        }

        assertEquals(80f, tv.bounds("on").height)
        assertEquals(80f, tv.bounds("off").height)
        // The ink of drawing 01: 61 to 121 down in a place that starts at 48, and 34 of the 56 under it for the small one.
        val on = tv.drawn(tv.bounds("on")) { it == SysColor.onSurface }
        assertEquals(13f, on.top, 1f)
        assertEquals(73f, on.bottom, 1f)
        val off = tv.drawn(tv.bounds("off")) { it == SysColor.onSurfaceVariant }
        assertEquals(44f / 64f, off.height / on.height, 0.03f)
        assertEquals(74f, off.bottom - 80f, 2f)
    }

    @Test
    fun `it is read once`() {
        tv.show { CathodeTheme { RowTitle("Continue watching", active = true) } }

        tv.compose.onAllNodesWithText("Continue watching").assertCountEquals(1)
    }

    @Test
    fun `badges are round, red only when live`() {
        tv.show {
            CathodeTheme {
                Row {
                    BadgePill(Badge.Live, Modifier.testTag("live"))
                    BadgePill(Badge.Text("21:37"), Modifier.testTag("length"))
                }
            }
        }

        val live = tv.bounds("live")
        assertEquals(40f, live.height)
        assertEquals(84f, live.width, 2f)
        assertNear(live, tv.drawn(live) { it == SysColor.primary })
        assertEquals(90f, tv.bounds("length").width, 2f)
        tv.compose.onAllNodesWithText("LIVE").assertCountEquals(1)
    }
}
