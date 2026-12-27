package io.github.andrianleah.cathode.feature.report

import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.model.Report
import io.github.andrianleah.cathode.core.testing.FakeReports
import io.github.andrianleah.cathode.core.testing.TvRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The drawings under "Crash reports", saved for scripts/compare-pictures.py. */
@RunWith(RobolectricTestRunner::class)
class ReportPictureTest {
    @get:Rule val tv = TvRule()

    private fun save(name: String, report: Report, afterCrash: Boolean) {
        var shown = false
        tv.show { CathodeTheme { ReportPage(report, afterCrash, onShown = { shown = true }, onLeave = {}) } }
        tv.compose.waitUntil(5_000) { shown }
        tv.savePicture(name)
    }

    @Test fun `after a crash`() = save("report-after-a-crash", FakeReports.CRASHED, afterCrash = true)
    @Test fun `from Settings`() = save("report-from-settings", FakeReports.CRASHED, afterCrash = false)
    @Test fun `from Settings, without a crash`() = save("report-without-a-crash", FakeReports.NOTHING_CRASHED, afterCrash = false)
}
