package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import io.github.andrianleah.cathode.core.designsystem.R
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.testing.TvRule
import io.github.andrianleah.cathode.core.testing.assertNear
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals

/** Buttons that are chosen, or on, and those that are only words. */
@RunWith(RobolectricTestRunner::class)
class ButtonsTest {
    @get:Rule val tv = TvRule()

    private fun show() = tv.show {
        CathodeTheme {
            Row(Modifier.offset(100.dp, 100.dp), Arrangement.spacedBy(20.dp)) {
                TextButton("Remove", {}, Modifier.testTag("text"))
                ActionButton("Subscribed", {}, Modifier.testTag("chosen"), chosen = true)
                IconButton(R.drawable.symbol_thumb_up_filled, "Like", {}, Modifier.testTag("on"), on = true)
                ActionButton("Subscribe", {}, Modifier.testTag("red"))
                PillButton(R.drawable.symbol_thumb_up_filled, "Skip sponsor", {}, Modifier.testTag("red pill"))
            }
        }
    }

    private fun focus(tag: String) {
        tv.compose.onNodeWithTag(tag).requestFocus()
        tv.compose.waitForIdle()
    }

    /** The colour just inside corners of 24 px, which a round button of 80 does not reach. */
    private fun inCorner(tag: String) = tv.colorAt(tv.bounds(tag).topLeft + Offset(8f, 8f))

    @Test
    fun `what is chosen or on is deep red, squarer`() {
        show()
        focus("text")
        listOf("chosen", "on").forEach {
            assertNear(tv.bounds(it), tv.drawn(tv.bounds(it)) { color -> color == SysColor.primaryContainer })
            assertEquals(SysColor.primaryContainer, inCorner(it), it)
            tv.drawn(tv.bounds(it)) { color -> color == SysColor.onPrimaryContainer }
        }
    }

    @Test
    fun `with the focus they are white, and keep their corners`() {
        show()
        listOf("chosen", "on").forEach {
            focus(it)
            assertNear(tv.bounds(it), tv.drawn(tv.bounds(it)) { color -> color == SysColor.inverseSurface })
            assertEquals(SysColor.inverseSurface, inCorner(it), it)
        }
    }

    @Test
    fun `one of words is its words alone until the focus is on it, then white and round`() {
        show()
        focus("chosen")
        val button = tv.bounds("text")
        assertEquals(80f, button.height)
        val words = tv.drawn(button) { it == SysColor.onSurface }
        assertEquals(button.left + 32f, words.left, 4f)
        assertEquals(Color.Black, tv.colorAt(button.centerLeft + Offset(6f, 0f)))

        focus("text")
        assertNear(button, tv.drawn(button) { it == SysColor.inverseSurface })
        assertEquals(Color.Black, inCorner("text"))
    }

    @Test
    fun `the words of a red one are bold, with the focus or not`() {
        show()
        focus("text")
        val atRest = listOf("red", "red pill").map { tv.bounds(it).width }
        assertEquals(204f, atRest[0], 2f) // As drawn.

        assertEquals(atRest, listOf("red", "red pill").map { focus(it); tv.bounds(it).width })
    }
}
