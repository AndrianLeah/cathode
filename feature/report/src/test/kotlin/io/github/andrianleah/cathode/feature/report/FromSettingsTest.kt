package io.github.andrianleah.cathode.feature.report

import androidx.compose.ui.test.onNodeWithText
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.testing.FakeReports
import io.github.andrianleah.cathode.core.testing.TvRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals

/** The page that Settings opens: the last crash, or none. */
@RunWith(RobolectricTestRunner::class)
class FromSettingsTest {
    @get:Rule val tv = TvRule()

    private fun show(reports: FakeReports) = tv.show { CathodeTheme { FromSettings(reports, onLeave = {}) } }

    @Test
    fun `it has the last crash, which then counts as shown`() {
        val reports = FakeReports(last = FakeReports.CRASHED)
        show(reports)
        tv.compose.onNodeWithText("Read the report there, then choose how to send it").assertExists()
        tv.compose.waitUntil(5_000) { reports.shown.isNotEmpty() }
        assertEquals(listOf(FakeReports.CRASHED), reports.shown)
    }

    @Test
    fun `without one it has the version and the TV, and a crash that is found meanwhile takes its place`() {
        val reports = FakeReports()
        show(reports)
        tv.compose.waitForIdle()
        tv.compose.onNodeWithText("Write what is wrong, then choose how to send it").assertExists()
        tv.compose.runOnIdle { reports.last.value = FakeReports.CRASHED }
        tv.compose.onNodeWithText("Read the report there, then choose how to send it").assertExists()
    }
}
