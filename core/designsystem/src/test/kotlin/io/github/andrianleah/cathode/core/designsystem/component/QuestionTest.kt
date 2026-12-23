package io.github.andrianleah.cathode.core.designsystem.component

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithText
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.testing.TvRule
import io.github.andrianleah.cathode.core.testing.assertNear
import io.github.andrianleah.cathode.core.testing.get
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals

/** The draft "Remove a question" over a white page, in px of the drawings. */
@RunWith(RobolectricTestRunner::class)
class QuestionTest {
    @get:Rule val tv = TvRule()

    private val heard = mutableListOf<String>()

    private fun show(title: String = "Remove Living room from this TV?") = tv.show {
        CathodeTheme {
            BackHandler { heard += "page's back" }
            Box(Modifier.fillMaxSize().background(Color.White).onKeyEvent { heard += "page's key"; false }.focusable().testTag("page"))
            Question(
                title,
                "This deletes only the sign-in kept on this TV: the account itself doesn't change.\nTo use it here again, you sign in with a new code.",
                first = Choice("Cancel") { heard += "cancel" },
                second = Choice("Remove") { heard += "remove" },
                onDismiss = { heard += "dismiss" },
            )
        }
    }

    @Test
    fun `it stands halfway down on black, which fades out over the page`() {
        show()

        assertNear(Rect(176f, 616f, 336f, 696f), tv.drawn(Rect(0f, 600f, 360f, 1000f)) { it == SysColor.inverseSurface }, 3f)
        val title = tv.drawn(Rect(0f, 300f, 1290f, 480f)) { it == SysColor.onSurface }
        assertNear(Rect(180f, 396f, 1244f, 457f), title, 6f)
        val body = tv.drawn(Rect(0f, 480f, 1290f, 600f)) { it == SysColor.onSurfaceVariant }
        assertNear(Rect(176f, 497f, 1192f, 564f), body, 6f)

        tv.savePicture("remove-a-question")
        val screen = tv.screen()
        fun shade(x: Float) = screen[Offset(x, 1000f)].red
        assertEquals(0f, shade(4f))
        assertEquals(0f, shade(1290f))
        assertEquals(0.12f, shade(1620f), 0.01f)
        assertEquals(0.12f, shade(1910f), 0.01f)
    }

    @Test
    fun `the focus starts on the first answer and stays among the two`() {
        show()
        tv.compose.onNodeWithText("Cancel").assertIsFocused()
        listOf(Key.DirectionLeft, Key.DirectionUp, Key.DirectionDown).forEach { tv.press(it) }
        tv.compose.onNodeWithText("Cancel").assertIsFocused()
        tv.press(Key.DirectionCenter)

        tv.press(Key.DirectionRight, times = 3)
        tv.compose.onNodeWithText("Remove").assertIsFocused()
        tv.press(Key.DirectionCenter)

        assertEquals(listOf("cancel", "remove"), heard)
    }

    @Test
    fun `Back dismisses it, and the page hears nothing`() {
        show()
        tv.back()
        tv.compose.waitForIdle()
        assertEquals(listOf("dismiss"), heard)
    }

    @Test
    fun `a long title takes the lines it needs, still in the middle`() {
        show("Remove Grandmother's living room upstairs from this TV?")
        val title = tv.drawn(Rect(0f, 200f, 1290f, 520f)) { it == SysColor.onSurface }
        assertEquals(true, title.height > 100f && title.right <= 1296f, "$title")
        val cancel = tv.drawn(Rect(0f, 600f, 1290f, 1000f)) { it == SysColor.inverseSurface }
        assertEquals(736f, cancel.bottom, 2f)
    }
}
