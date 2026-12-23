package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import io.github.andrianleah.cathode.core.designsystem.R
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

/** The keys of drawings 5 and 45, in their px. */
@RunWith(RobolectricTestRunner::class)
class KeyTest {
    @get:Rule val tv = TvRule()

    private var pressed = mutableListOf<String>()

    private fun show() = tv.show {
        CathodeTheme {
            Row(Modifier.offset(100.dp, 100.dp), Arrangement.spacedBy(20.dp)) {
                Key(KeyFace.Sign("b"), "b", { pressed += "b" }, Modifier.testTag("b"))
                Key(KeyFace.Symbol(R.drawable.symbol_backspace), "Erase", { pressed += "erase" }, Modifier.testTag("erase"))
                Key(KeyFace.Space, "Space", { pressed += " " }, Modifier.width(216.dp).testTag("space"))
                Key(KeyFace.Voice, "Speak", { pressed += "voice" }, Modifier.testTag("voice"))
            }
        }
    }

    private fun focus(tag: String) {
        tv.compose.onNodeWithTag(tag).requestFocus()
        tv.compose.waitForIdle()
    }

    private fun draws(tag: String, color: Color, around: Float = 0f) = tv.drawn(tv.bounds(tag).inflate(around)) { it == color }

    @Test
    fun `a sign alone, in a white circle with the focus`() {
        show()
        focus("erase")
        val key = tv.bounds("b")
        assertEquals(Rect(200f, 200f, 280f, 280f), key)
        assertEquals(key.center.x, draws("b", SysColor.onSurface).center.x, 2f)
        assertEquals(Color.Black, tv.colorAt(key.center - Offset(0f, 30f)))

        focus("b")
        assertNear(key, draws("b", SysColor.inverseSurface))
        assertEquals(Color.Black, tv.colorAt(key.topLeft + Offset(8f, 8f)))
        draws("b", SysColor.inverseOnSurface)
    }

    @Test
    fun `an icon in place of a sign`() {
        show()
        focus("b")
        val glyph = draws("erase", SysColor.onSurface)
        assertNear(Rect(342.9f, 226f, 378f, 254f), glyph, 1.5f)
    }

    @Test
    fun `the space bar is a line, as wide as it is let`() {
        show()
        focus("b")
        val key = tv.bounds("space")
        assertEquals(432f, key.width)
        val line = Rect(key.left + 56f, key.top + 36f, key.right - 56f, key.bottom - 36f)
        assertNear(line, draws("space", SysColor.onSurfaceVariant))

        focus("space")
        assertNear(key, draws("space", SysColor.inverseSurface))
        assertNear(line, tv.drawn(line.inflate(4f)) { it == SysColor.inverseOnSurface })
    }

    @Test
    fun `the voice key is a red cookie a little over the others, white with the focus`() {
        show()
        focus("b")
        val cookie = tv.bounds("voice").run { Rect(left - 6f, top - 6f, right + 5f, bottom + 4f) }
        assertNear(cookie, draws("voice", SysColor.primary, around = 10f), 1.5f)
        draws("voice", SysColor.onPrimary)

        focus("voice")
        assertNear(cookie, draws("voice", SysColor.inverseSurface, around = 10f), 1.5f)
        draws("voice", SysColor.inverseOnSurface)
    }

    @Test
    fun `with OK down its corners tighten, and it is pressed once however long that lasts`() {
        show()
        focus("b")
        val corner = tv.bounds("b").topLeft + Offset(8f, 8f)
        tv.compose.onRoot().performKeyInput { keyDown(Key.DirectionCenter) }
        tv.compose.waitForIdle()
        assertEquals(SysColor.inverseSurface, tv.colorAt(corner))
        tv.compose.onRoot().performKeyInput {
            advanceEventTime(1_000)
            keyUp(Key.DirectionCenter)
        }
        tv.compose.waitForIdle()
        assertEquals(Color.Black, tv.colorAt(corner))
        assertEquals(listOf("b"), pressed.toList())
    }

    @Test
    fun `each is one thing to a service that reads the screen`() {
        show()
        mapOf("b" to "b", "erase" to "Erase", "space" to "Space", "voice" to "Speak").forEach { (tag, says) ->
            tv.compose.onNodeWithTag(tag).assertContentDescriptionEquals(says)
            assertTrue(tv.isOneToRead(tag), tag)
        }
    }
}
