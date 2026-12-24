package io.github.andrianleah.cathode.feature.update

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.model.NewVersion
import io.github.andrianleah.cathode.core.model.UpdateState
import io.github.andrianleah.cathode.core.navigation.Quiet
import io.github.andrianleah.cathode.core.testing.FakeScreen
import io.github.andrianleah.cathode.core.testing.FakeUpdates
import io.github.andrianleah.cathode.core.testing.TvRule
import io.github.andrianleah.cathode.core.testing.assertNear
import io.github.andrianleah.cathode.core.testing.assertWhole
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class UpdateQuestionTest {
    @get:Rule val tv = TvRule()

    private val updates = FakeUpdates()
    private val quiet = Quiet()
    private val screen = FakeScreen()
    private var pageKeys = 0

    /** A page of two boxes with the focus on the second, and nothing known of a newer version. */
    private fun show() {
        tv.show {
            Pages(updates, quiet, screen) {
                val second = remember { FocusRequester() }
                LaunchedEffect(Unit) { second.requestFocus() }
                Row(Modifier.onKeyEvent { pageKeys++; false }) {
                    Box(Modifier.size(100.dp).testTag("page 0").focusable())
                    Box(Modifier.size(100.dp).testTag("page 1").focusRequester(second).focusable())
                }
            }
        }
        tv.compose.onNodeWithTag("page 1").assertIsFocused()
    }

    private fun comes(state: UpdateState) {
        tv.compose.runOnIdle { updates.state.value = state }
        tv.compose.waitForIdle()
    }

    /** The question as it comes by itself, over a page that nobody has touched for a while. */
    private fun showReady(version: NewVersion = next) {
        show()
        tv.after(2_000)
        comes(UpdateState.Ready(version))
        assertFocused("Update now")
    }

    private fun assertFocused(answer: String) = tv.compose.onNodeWithText(answer).assertIsFocused().let { }

    private fun assertNotThere() {
        tv.compose.onNodeWithText("Cathode 1.1 is ready").assertDoesNotExist()
        tv.compose.onNodeWithTag("page 1").assertIsFocused()
    }

    private fun words() = tv.placed(hasText("", substring = true)).map { it.config[SemanticsProperties.Text].single().text }

    @Test
    fun `a version found by itself waits until no key was pressed for two seconds`() {
        show()
        tv.press(Key.DirectionDown)
        comes(UpdateState.Ready(next))
        assertNotThere()
        tv.after(1_500)
        tv.press(Key.DirectionDown)
        tv.after(1_800)
        assertNotThere()

        tv.after(200)
        assertFocused("Update now")
        assertEquals(listOf("Cathode 1.1 is ready", changes.joinToString("\n"), "Update now", "Later"), words())
    }

    @Test
    fun `not at all while the player is in front, nor at once as the pages are back`() {
        show()
        tv.compose.runOnIdle { screen.leave() }
        comes(UpdateState.Ready(next))
        tv.after(10_000)
        assertNotThere()

        tv.compose.runOnIdle { screen.comeBack() }
        tv.after(1_800)
        assertNotThere()
        tv.after(200)
        assertFocused("Update now")
    }

    @Test
    fun `asked for by hand it shows as soon as it is found`() {
        show()
        tv.press(Key.DirectionCenter)
        tv.compose.runOnIdle { quiet.expected() }
        comes(UpdateState.Looking)
        assertNotThere()
        comes(UpdateState.Ready(next))
        assertFocused("Update now")
    }

    @Test
    fun `what is no offer asks nothing`() {
        show()
        tv.after(2_000)
        for (state in listOf(UpdateState.Looking, UpdateState.UpToDate, UpdateState.NoAnswer, UpdateState.Unknown)) {
            comes(state)
            assertEquals(emptyList(), words(), "$state")
            assertNotThere()
        }
    }

    @Test
    fun `Update now installs it, and the question stays`() {
        showReady()
        tv.press(Key.DirectionCenter)
        assertEquals(1, updates.updates)
        assertEquals(0, updates.laters)
        assertFocused("Update now")
    }

    @Test
    fun `Later and Back leave it, and the focus is back where it was`() {
        showReady()
        tv.press(Key.DirectionRight)
        assertFocused("Later")
        tv.press(Key.DirectionCenter)
        assertEquals(1, updates.laters)
        comes(UpdateState.Unknown)
        assertNotThere()

        comes(UpdateState.Ready(next))
        tv.after(2_000)
        tv.back()
        assertEquals(2, updates.laters)
        comes(UpdateState.Unknown)
        assertNotThere()
        assertEquals(0, updates.updates)
    }

    @Test
    fun `no page below gets a key, and what comes next stays though keys are pressed`() {
        showReady()
        val before = pageKeys
        listOf(Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight, Key.DirectionRight).forEach { tv.press(it) }
        assertFocused("Later")
        assertEquals(before, pageKeys)
        comes(UpdateState.NotAllowed(next))
        assertFocused("Open the TV's settings")
    }

    @Test
    fun `a download shows how far it is, and Cancel and Back leave it`() {
        showReady()
        comes(UpdateState.Downloading(next, 6_200_000, 14_100_000))
        assertEquals(listOf("Updating to Cathode 1.1", "6 of 14 MB", "Cancel"), words())
        val wave = tv.drawn(Rect(0f, 470f, 1400f, 525f)) { it == SysColor.primary }
        assertNear(Rect(176f, 486f, 660f, 514f), wave, 4f)

        assertFocused("Cancel")
        tv.press(Key.DirectionCenter)
        assertEquals(1, updates.laters)
        tv.back()
        assertEquals(2, updates.laters)
    }

    @Test
    fun `a download makes the question again only for another number`() {
        showReady()
        comes(UpdateState.Downloading(next, 6_000_000, 14_000_000))
        fun madeUpTo(bytes: Long) = tv.composed("Question") { comes(UpdateState.Downloading(next, bytes, 14_000_000)) }
        assertEquals(0, (1..4).sumOf { madeUpTo(6_000_000 + it * 100_000L) })
        assertNear(Rect(176f, 486f, 176f + 1120 * 6.4f / 14, 514f), tv.drawn(Rect(0f, 470f, 1400f, 525f)) { it == SysColor.primary }, 12f)

        assertTrue(madeUpTo(6_600_000) > 0)
        assertEquals("7 of 14 MB", words()[1])
    }

    @Test
    fun `Android has to allow it first, which its settings do`() {
        showReady()
        comes(UpdateState.NotAllowed(next))
        assertFocused("Open the TV's settings")
        tv.press(Key.DirectionCenter)
        assertEquals(1, updates.settingsOpened)
        assertEquals(0, updates.updates)
        tv.press(Key.DirectionRight)
        assertFocused("Not now")
        tv.press(Key.DirectionCenter)
        assertEquals(1, updates.laters)
    }

    @Test
    fun `while Android installs it the last picture stays, with no button that does nothing`() {
        showReady()
        comes(UpdateState.Downloading(next, 14_100_000, 14_100_000))
        comes(UpdateState.Installing(next))
        assertEquals(listOf("Updating to Cathode 1.1", "14 of 14 MB"), words())
        assertEquals(emptyList(), tv.placed(hasClickAction()))
        val before = pageKeys
        listOf(Key.DirectionCenter, Key.DirectionLeft, Key.DirectionDown).forEach { tv.press(it) }
        assertEquals(before, pageKeys)

        // Android's own question covers the pages, and here nobody says yes to it.
        tv.compose.runOnIdle { screen.leave() }
        tv.after(1_000)
        tv.compose.runOnIdle { screen.comeBack() }
        tv.after(100)
        assertEquals(listOf("Updating to Cathode 1.1", "14 of 14 MB"), words())
        comes(UpdateState.Ready(next))
        assertFocused("Update now")
    }

    @Test
    fun `when it did not work it can be tried again`() {
        showReady()
        comes(UpdateState.Failed(next))
        assertEquals(listOf("The update did not work", "Cathode 1.0 is still here, as it was.", "Try again", "Later"), words())
        assertFocused("Try again")
        tv.press(Key.DirectionCenter)
        assertEquals(1, updates.updates)
        tv.press(Key.DirectionRight)
        tv.press(Key.DirectionCenter)
        assertEquals(1, updates.laters)
    }

    @Test
    fun `six changes of two hundred letters each fit, with the answers under them`() {
        val long = List(6) { "$it: " + "What was slow is quick now, wherever it is shown. ".repeat(4).take(197) }
        assertTrue(long.all { it.length == 200 })
        showReady(NewVersion("1.1", long))
        tv.assertWhole()
        val answers = tv.placed(hasText("Later")).single().boundsInRoot
        val title = tv.placed(hasText("Cathode 1.1 is ready")).single().boundsInRoot
        assertTrue(title.top > 40f && answers.bottom < 1040f, "from ${title.top} to ${answers.bottom}")
    }

    @Test
    fun `a version that says nothing of itself is asked about all the same`() {
        showReady(NewVersion("1.1", emptyList()))
        assertEquals(listOf("Cathode 1.1 is ready", "Update now", "Later"), words())
    }
}
