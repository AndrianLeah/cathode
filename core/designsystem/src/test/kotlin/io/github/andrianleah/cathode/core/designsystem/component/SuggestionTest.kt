package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.testing.TvRule
import io.github.andrianleah.cathode.core.testing.assertNear
import io.github.andrianleah.cathode.core.testing.isOneToRead
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The suggestions of drawing 5 and draft 2, in their px. */
@RunWith(RobolectricTestRunner::class)
class SuggestionTest {
    @get:Rule val tv = TvRule()

    private fun show() = tv.show {
        CathodeTheme {
            Column(Modifier.offset(100.dp, 100.dp).width(300.dp)) {
                SuggestionRow("cabin by hand", typed = 3, past = true, {}, Modifier.testTag("past"))
                SuggestionRow("cabinet from one oak board, planed and glued", typed = 3, past = false, {}, Modifier.testTag("long"))
                SuggestionRow("cab", typed = 3, past = false, {}, Modifier.testTag("typed"))
            }
        }
    }

    private fun focus(tag: String) {
        tv.compose.onNodeWithTag(tag).requestFocus()
        tv.compose.waitForIdle()
    }

    private fun draws(tag: String, color: Color, from: Float = 0f) = tv.drawn(tv.bounds(tag).run { copy(left = left + from) }) { it == color }

    @Test
    fun `what it adds to what you typed stands out`() {
        show()
        focus("typed")
        val row = tv.bounds("past")
        assertEquals(80f, row.height)
        assertEquals(row.left + 96f, draws("past", SysColor.onSurfaceVariant, from = 90f).left, 4f)
        val rest = draws("past", SysColor.onSurface)
        assertEquals(row.left + 152f, rest.left, 5f)
        assertEquals(row.right - 32f, rest.right, 6f)
        assertTrue(draws("past", SysColor.onSurfaceVariant).left in row.left + 32f..row.left + 42f) // The icon.
    }

    @Test
    fun `as wide as its words, white with the focus`() {
        show()
        focus("past")
        val row = tv.bounds("past")
        assertTrue(row.width in 330f..360f, "$row") // 345 in the drawing.
        assertNear(row, draws("past", SysColor.inverseSurface))
        assertEquals(row.left + 96f, draws("past", SysColor.inverseOnSurface, from = 90f).left, 4f)
    }

    @Test
    fun `too long, it ends within its room`() {
        show()
        assertEquals(Rect(200f, 280f, 800f, 360f), tv.bounds("long"))
        assertTrue(draws("long", SysColor.onSurface).right <= 768f)
    }

    @Test
    fun `it is one thing to a service that reads the screen`() {
        show()
        tv.compose.onNodeWithTag("past").assertContentDescriptionEquals("cabin by hand")
        assertTrue(tv.isOneToRead("past"))
    }
}
