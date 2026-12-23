package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import io.github.andrianleah.cathode.core.designsystem.R
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.testing.TvRule
import io.github.andrianleah.cathode.core.testing.assertNear
import io.github.andrianleah.cathode.core.testing.get
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

@RunWith(RobolectricTestRunner::class)
class MessageTest {
    @get:Rule val tv = TvRule()

    private fun show(kind: MessageKind, title: String, body: String, onAction: () -> Unit = {}) = tv.show {
        CathodeTheme { Message(kind, title, body, "Try again", onAction) }
    }

    private fun showOffline(onAction: () -> Unit = {}) = show(
        MessageKind.Offline,
        "You're offline",
        "Cathode picks up where you left off when the connection is back.",
        onAction,
    )

    @Test
    fun `everything stands where the drawing has it`() {
        showOffline()

        assertEquals(Rect(840f, 220f, 1160f, 540f), tv.bounds("message shape"))
        assertEquals(588f to 676f, tv.bounds("message title").run { top to bottom })
        assertEquals(692f to 732f, tv.bounds("message body").run { top to bottom })
        val button = tv.bounds("action")
        assertEquals(780f to 860f, button.top to button.bottom)
        assertEquals(1000f, button.center.x, 0.5f)
        assertEquals(192f, button.width, 2f)
        assertEquals(1000f, tv.bounds("message title").center.x, 0.5f)
        tv.savePicture("34-offline")
    }

    @Test
    fun `an error has its own shape and colours`() {
        show(MessageKind.Error, "Something went wrong", "Try again in a moment. If it keeps happening, restart Cathode.")

        val shape = tv.bounds("message shape")
        val sunny = tv.drawn(shape) { it == SysColor.errorContainer }
        assertEquals(316f, sunny.width, 4f)
        assertEquals(80f, tv.drawn(shape) { it == SysColor.error }.width, 4f)
        tv.savePicture("35-error")
    }

    @Test
    fun `what has not begun is quiet, and stands in the middle of a screen without a rail`() {
        tv.show {
            CathodeTheme { Message(MessageKind.Upcoming, "Not yet", "Live in 5 minutes", "Go back", {}, start = Space.playerSide) }
        }

        val shape = tv.bounds("message shape")
        assertEquals(960f, shape.center.x, 0.5f)
        assertEquals(960f, tv.bounds("action").center.x, 0.5f)
        assertEquals(960f, tv.drawn(shape) { it == SysColor.surfaceContainerHigh }.center.x, 2f)
        tv.drawn(shape) { it == SysColor.onSurfaceVariant }
    }

    @Test
    fun `signed out and empty have their own shapes, with the page's icon in them`() {
        var kind by mutableStateOf(MessageKind.SignedOut)
        var icon by mutableStateOf(R.drawable.symbol_subscriptions)
        tv.show { CathodeTheme { Message(kind, "Sign in to see your channels", "New videos show up here.", "Sign in", {}, icon = icon) } }
        fun shown(): List<Boolean> {
            val shape = tv.bounds("message shape")
            assertEquals(310f, tv.drawn(shape) { it == SysColor.surfaceContainerHigh }.run { maxOf(width, height) }, 10f)
            val screen = tv.screen()
            return (0 until 1024).map { screen[Offset(shape.left + (it % 32) * 10f, shape.top + (it / 32) * 10f)] == SysColor.onSurfaceVariant }
        }
        val subscriptions = shown()
        icon = R.drawable.symbol_video_library
        val library = shown()
        kind = MessageKind.Empty
        val empty = shown()

        assertNotEquals(subscriptions, library)
        assertEquals(library, empty)
    }

    @Test
    fun `without anything to do it has no button, and stands in the middle all the same`() {
        tv.show { CathodeTheme { Message(MessageKind.Empty, "Nothing saved yet", "They wait here for you.", action = null, {}) } }

        tv.compose.onNodeWithTag("action").assertDoesNotExist()
        val top = tv.bounds("message shape").top
        assertEquals(1080f - top, tv.bounds("message body").bottom)
    }

    @Test
    fun `its button has the focus at once, and OK presses it once`() {
        var pressed = 0
        showOffline { pressed++ }

        tv.compose.onNodeWithText("Try again").assertIsFocused()
        tv.press(Key.DirectionCenter)

        tv.compose.runOnIdle { assertEquals(1, pressed) }
    }

    @Test
    fun `the button with the focus is white`() {
        showOffline()

        assertNear(tv.bounds("action"), tv.drawn(tv.bounds("action")) { it == SysColor.inverseSurface })
    }

    /** As on a device, where nothing listens yet when the focus lands. */
    @Test
    fun `a button that has the focus as it appears is white`() {
        val button = FocusRequester()
        var there by mutableStateOf(false)
        tv.show {
            if (there) {
                DisposableEffect(Unit) { // Before the button's own effects.
                    button.requestFocus()
                    onDispose {}
                }
                CathodeTheme { ActionButton("Try again", {}, Modifier.focusRequester(button)) }
            }
        }

        there = true

        tv.compose.onNodeWithTag("action").assertIsFocused()
        assertNear(tv.bounds("action"), tv.drawn(tv.bounds("action")) { it == SysColor.inverseSurface })
    }

    @Test
    fun `waiting shows Material's indicator in the middle of the page`() {
        tv.compose.mainClock.autoAdvance = false
        tv.show { CathodeTheme { Loading() } }
        tv.compose.mainClock.advanceTimeByFrame()

        assertEquals(Rect(952f, 492f, 1048f, 588f), tv.bounds("loading"))
        val shape = tv.drawn(tv.bounds("loading")) { it == SysColor.primary }
        assertEquals(1000f, shape.center.x, 2f)
        assertEquals(68f, shape.width, 8f) // It turns and changes shape inside 76.
        tv.savePicture("33-loading")
    }
}
