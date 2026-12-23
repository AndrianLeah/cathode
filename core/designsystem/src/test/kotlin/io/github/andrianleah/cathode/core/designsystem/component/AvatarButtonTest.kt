package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.requestFocus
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

/** A channel's picture among the player's controls, over a video of one colour. */
@RunWith(RobolectricTestRunner::class)
class AvatarButtonTest {
    @get:Rule val tv = TvRule()

    private val video = Color(0xFF203040)
    private var clicks = 0

    private fun show(enabled: Boolean = true) = tv.show {
        CathodeTheme {
            Box(Modifier.fillMaxSize().background(video)) {
                Row(Modifier.offset(100.dp, 100.dp), Arrangement.spacedBy(20.dp)) {
                    TextButton("Before", {}, Modifier.width(120.dp).testTag("before"))
                    AvatarButton("Polar Notes", null, "About Polar Notes", { clicks++ }, Modifier.testTag("channel"), enabled)
                    TextButton("After", {}, Modifier.testTag("after"))
                }
            }
        }
    }

    private fun focus(tag: String) {
        tv.compose.onNodeWithTag(tag).requestFocus()
        tv.compose.waitForIdle()
    }

    @Test
    fun `it is the picture alone until the focus is on it, then with white around it, past its own room`() {
        show()
        focus("before")
        val room = tv.bounds("channel")
        assertEquals(80f, room.width)
        assertEquals(80f, room.height)
        val around = Rect(room.left - 24, room.top - 24, room.right + 24, room.bottom + 24)
        assertNear(room, tv.drawn(around) { it == avatarColor("Polar Notes") })
        assertEquals(video, tv.colorAt(room.centerLeft - Offset(6f, 0f)))

        focus("channel")

        assertEquals(room, tv.bounds("channel"))
        assertNear(Rect(room.center, 52f), tv.drawn(around) { it == SysColor.inverseSurface })
        assertNear(room, tv.drawn(around) { it == avatarColor("Polar Notes") })
    }

    @Test
    fun `it says what OK does, which it does once`() {
        show()
        focus("channel")
        tv.compose.onNodeWithTag("channel").assertContentDescriptionEquals("About Polar Notes")

        tv.press(Key.DirectionCenter)

        assertEquals(1, clicks)
    }

    @Test
    fun `disabled, it looks the same and the focus passes over it`() {
        show(enabled = false)
        focus("before")
        val room = tv.bounds("channel")
        assertNear(room, tv.drawn(room) { it == avatarColor("Polar Notes") })
        tv.compose.onNodeWithTag("channel").assertIsNotEnabled()

        tv.press(Key.DirectionRight)

        tv.compose.onNodeWithTag("after").assertIsFocused()
    }
}
