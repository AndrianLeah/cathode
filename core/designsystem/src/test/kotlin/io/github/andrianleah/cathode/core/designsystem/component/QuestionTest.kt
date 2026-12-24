package io.github.andrianleah.cathode.core.designsystem.component

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
import io.github.andrianleah.cathode.core.designsystem.token.CathodeColor
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.testing.TvRule
import io.github.andrianleah.cathode.core.testing.assertNear
import io.github.andrianleah.cathode.core.testing.get
import io.github.andrianleah.cathode.core.testing.isAbout
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The draft "Remove a question" over a white page, in px of the drawings. */
@RunWith(RobolectricTestRunner::class)
class QuestionTest {
    @get:Rule val tv = TvRule()

    private val heard = mutableListOf<String>()
    private var arrived by mutableStateOf(false)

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
            if (arrived) BackHandler { heard += "late page's back" }
        }
    }

    @Test
    fun `Back is its own, also when something that uses Back arrives on the page under it`() {
        show()
        tv.compose.runOnIdle { arrived = true }
        tv.compose.waitForIdle()
        tv.back()
        assertEquals(listOf("dismiss"), heard)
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

    private val cancel = Choice("Cancel") { heard += "cancel" }
    private var done by mutableFloatStateOf(6 / 14f)

    /** One that goes on by itself, from what [asked] says of it to the next. */
    private inner class Asked(val title: String, val body: String, val first: Choice?, val second: Choice?, val moves: Boolean)

    private val downloads = Asked("Updating to Cathode 1.1", "6 of 14 MB", cancel, null, moves = true)
    private val installs = Asked("Updating to Cathode 1.1", "14 of 14 MB", null, null, moves = true)
    private val failed = Asked("The update did not work", "Cathode 1.0 is still here, as it was.", Choice("Try again") {}, Choice("Later") {}, moves = false)
    private var asked by mutableStateOf(downloads)

    private fun showGoingOn(from: Asked = downloads) {
        asked = from
        tv.show {
            CathodeTheme {
                Box(Modifier.fillMaxSize().background(Color.White).onKeyEvent { heard += "page's key"; false }.focusable())
                val now = asked
                Question(
                    now.title, now.body, now.first, now.second, onDismiss = { heard += "dismiss" },
                    progress = { done }.takeIf { now.moves },
                )
            }
        }
    }

    private fun goOn(to: Asked) {
        tv.compose.runOnIdle { asked = to }
        tv.compose.waitForIdle()
    }

    /** The places of drawing 15 of casting and updates. */
    @Test
    fun `one that shows progress has a wave under its title, how far it is, and one answer`() {
        showGoingOn()

        assertNear(Rect(176f, 486f, 652f, 514f), tv.drawn(Rect(0f, 470f, 1400f, 525f)) { it == SysColor.primary }, 3f)
        val track = CathodeColor.track.alpha
        assertNear(Rect(660f, 494f, 1296f, 506f), tv.drawn(Rect(0f, 470f, 1400f, 525f)) { it.isAbout(Color(track, track, track)) }, 3f)
        assertNear(Rect(177f, 541f, 309f, 561f), tv.drawn(Rect(0f, 526f, 1290f, 600f)) { it == SysColor.onSurfaceVariant }, 4f)
        assertNear(Rect(176f, 618f, 336f, 698f), tv.drawn(Rect(0f, 600f, 1290f, 1000f)) { it == SysColor.inverseSurface }, 3f)
        tv.compose.onNodeWithText("Cancel").assertIsFocused()
        listOf(Key.DirectionRight, Key.DirectionUp, Key.DirectionLeft, Key.DirectionDown).forEach { tv.press(it) }
        tv.compose.onNodeWithText("Cancel").assertIsFocused()
    }

    @Test
    fun `the wave goes on without the question being made again`() {
        showGoingOn()
        val made = tv.composed("Question") {
            tv.compose.runOnIdle { done = 1f }
            tv.compose.waitForIdle()
        }
        assertEquals(0, made)
        assertNear(Rect(176f, 486f, 1296f, 514f), tv.drawn(Rect(0f, 470f, 1400f, 525f)) { it == SysColor.primary }, 3f)
    }

    @Test
    fun `while there is nothing to answer all else stays in its place, and so does the focus`() {
        showGoingOn()
        goOn(installs)

        tv.compose.onNodeWithText("Cancel").assertDoesNotExist()
        assertNear(Rect(176f, 486f, 652f, 514f), tv.drawn(Rect(0f, 470f, 1400f, 525f)) { it == SysColor.primary }, 3f)
        listOf(Key.DirectionCenter, Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight).forEach { tv.press(it) }
        assertEquals(emptyList(), heard)
        tv.back()
        assertEquals(listOf("dismiss"), heard)
    }

    @Test
    fun `when it asks something else the focus starts on the first answer again`() {
        showGoingOn(installs)
        goOn(failed)
        tv.compose.onNodeWithText("Try again").assertIsFocused()

        tv.press(Key.DirectionRight)
        tv.compose.onNodeWithText("Later").assertIsFocused()
        goOn(downloads)
        tv.compose.onNodeWithText("Cancel").assertIsFocused()
        assertEquals(emptyList(), heard)
    }

    @Test
    fun `a text longer than the screen ends early, and its answers stay on the screen`() {
        showGoingOn(Asked("Cathode 1.1 is ready", List(40) { "Line $it" }.joinToString("\n"), Choice("Update now") {}, Choice("Later") {}, moves = false))
        val button = tv.drawn(Rect(0f, 0f, 420f, 1080f)) { it == SysColor.inverseSurface }
        assertTrue(button.bottom in 900f..1030f, "$button")
        val title = tv.drawn(Rect(0f, 0f, 1290f, 200f)) { it == SysColor.onSurface }
        assertTrue(title.top > 50f, "$title")
    }
}
