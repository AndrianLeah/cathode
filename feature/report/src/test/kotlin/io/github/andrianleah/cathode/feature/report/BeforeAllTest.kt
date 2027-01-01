package io.github.andrianleah.cathode.feature.report

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.testing.FakeReports
import io.github.andrianleah.cathode.core.testing.TvRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The report of a crash comes before the app, or doesn't come at all. */
@RunWith(RobolectricTestRunner::class)
class BeforeAllTest {
    @get:Rule val tv = TvRule()

    /** How often the app was made: a Home that crashes must not have begun. */
    private var made = 0

    private fun show(reports: FakeReports, wanted: Boolean = true) = tv.show {
        CathodeTheme {
            BeforeAll(reports, wanted) {
                SideEffect { made++ }
                Box(Modifier.size(50.dp).testTag("app"))
            }
        }
    }

    private fun assertApp() = tv.compose.onNodeWithTag("app").assertExists().let { }
    private fun assertNoPage() = tv.compose.onNodeWithText(TITLE).assertDoesNotExist()

    @Test
    fun `without a crash the app is there in the first frame`() {
        tv.compose.mainClock.autoAdvance = false
        show(FakeReports(waiting = false))
        assertApp()
    }

    /** Under it is the window, which has the opening's picture until the opening leaves. */
    @Test
    fun `the report stands on black of its own, whatever the window shows`() {
        val reports = FakeReports(waiting = true)
        tv.show {
            Box(Modifier.fillMaxSize().background(Color(0xFF004000)))
            CathodeTheme { BeforeAll(reports, wanted = true) {} }
        }
        tv.compose.waitForIdle()
        assertEquals(Color(0xFF004000), tv.screen()[4, 4], "while it looks, nothing is drawn over the window")

        reports.found.complete(FakeReports.CRASHED)
        tv.compose.waitForIdle()
        tv.compose.onNodeWithText(TITLE).assertExists()
        assertEquals(Color.Black, tv.screen()[4, 4])
    }

    @Test
    fun `with one the app hasn't begun until Continue`() {
        val reports = FakeReports(waiting = true)
        show(reports)
        tv.compose.waitForIdle()
        assertEquals(0, made)
        assertNoPage()

        reports.found.complete(FakeReports.CRASHED)
        tv.compose.waitForIdle()
        tv.compose.onNodeWithText(TITLE).assertExists()
        tv.compose.waitUntil(5_000) { reports.shown.isNotEmpty() }
        assertEquals(setOf(FakeReports.CRASHED), reports.shown)
        assertTrue(reports.left.isEmpty())
        assertEquals(0, made)

        tv.press(Key.DirectionCenter)
        tv.compose.waitForIdle()
        assertApp()
        assertNoPage()
        assertEquals(listOf(FakeReports.CRASHED), reports.left)
    }

    /** As when what the TV is plugged into changes, and the phone is about to read the code. */
    @Test
    fun `it stays when Android makes the screen again, and is gone for good once it was left`() {
        val reports = FakeReports(waiting = true)
        reports.found.complete(FakeReports.CRASHED)
        var first = true
        tv.show {
            CathodeTheme {
                BeforeAll(reports, wanted = first) {
                    SideEffect { made++ }
                    Box(Modifier.size(50.dp).testTag("app"))
                }
            }
        }
        tv.compose.waitForIdle()
        first = false // The same process: the pages are no longer the first.
        tv.restore()
        tv.compose.onNodeWithText(TITLE).assertExists()
        assertEquals(0, made)

        tv.press(Key.DirectionCenter)
        tv.restore()
        assertApp()
        assertNoPage()
    }

    /** As when the player crashes over the pages: Android brings back those, with what they had saved. */
    @Test
    fun `it comes before pages that were there without one and are back in a new process`() {
        var reports = FakeReports(waiting = false)
        tv.show { CathodeTheme { BeforeAll(reports, wanted = true) { Box(Modifier.size(50.dp).testTag("app")) } } }
        assertApp()

        reports = FakeReports(waiting = true)
        reports.found.complete(FakeReports.CRASHED)
        tv.restore()
        tv.compose.onNodeWithText(TITLE).assertExists()
        tv.compose.onNodeWithTag("app").assertDoesNotExist()
    }

    @Test
    fun `Back goes on to the app too`() {
        val reports = FakeReports(waiting = true)
        reports.found.complete(FakeReports.CRASHED)
        show(reports)
        tv.compose.waitForIdle()
        tv.back()
        tv.compose.waitForIdle()
        assertApp()
    }

    /** Or the next start would take it for a page that failed, and keep the next crash to itself. */
    @Test
    fun `it can be left before its code is drawn`() {
        val reports = FakeReports(waiting = true)
        reports.found.complete(FakeReports.CRASHED)
        tv.compose.mainClock.autoAdvance = false
        show(reports)
        repeat(20) { if (tv.compose.onAllNodesWithText(TITLE).fetchSemanticsNodes().isEmpty()) tv.compose.mainClock.advanceTimeByFrame() }
        assertTrue(reports.shown.isEmpty(), "the code isn't there yet")
        tv.back()
        assertEquals(listOf(FakeReports.CRASHED), reports.left)
    }

    @Test
    fun `with nothing to show after all it goes on`() {
        val reports = FakeReports(waiting = true)
        show(reports)
        reports.found.complete(null)
        tv.compose.waitForIdle()
        assertApp()
        assertNoPage()
        assertTrue(reports.shown.isEmpty())
    }

    @Test
    fun `where it isn't wanted the app is there at once, and the crash waits`() {
        val reports = FakeReports(waiting = true)
        reports.found.complete(FakeReports.CRASHED)
        tv.compose.mainClock.autoAdvance = false
        show(reports, wanted = false)
        assertApp()
        tv.compose.mainClock.advanceTimeBy(1_000)
        assertNoPage()
        assertTrue(reports.shown.isEmpty())
        assertTrue(reports.waiting)
    }

    private companion object {
        const val TITLE = "Cathode closed unexpectedly"
    }
}
