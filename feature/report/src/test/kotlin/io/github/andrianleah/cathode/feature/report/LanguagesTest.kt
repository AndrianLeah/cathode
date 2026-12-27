package io.github.andrianleah.cathode.feature.report

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.designsystem.theme.WithLanguage
import io.github.andrianleah.cathode.core.model.Language
import io.github.andrianleah.cathode.core.model.Report
import io.github.andrianleah.cathode.core.testing.FakeReports
import io.github.andrianleah.cathode.core.testing.TvRule
import io.github.andrianleah.cathode.core.testing.assertFits
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale

/** The page in every language Cathode speaks. */
@RunWith(RobolectricTestRunner::class)
class LanguagesTest {
    @get:Rule val tv = TvRule()

    private var speaks by mutableStateOf(Locale.ENGLISH)

    private fun assertFits(report: Report, afterCrash: Boolean, name: String) {
        var shown = false
        tv.show { CathodeTheme { WithLanguage(speaks) { ReportPage(report, afterCrash, onShown = { shown = true }, onLeave = {}) } } }
        tv.compose.waitUntil(5_000) { shown }
        tv.assertFits { speaks = it }
        // For a person to look at.
        for (language in Language.entries.mapNotNull { it.tag }) {
            tv.compose.runOnIdle { speaks = Locale.forLanguageTag(language) }
            tv.compose.waitForIdle()
            tv.savePicture("report-$name-$language")
        }
    }

    @Test fun `it fits after a crash`() = assertFits(FakeReports.CRASHED, afterCrash = true, "crashed")
    @Test fun `it fits from Settings`() = assertFits(FakeReports.CRASHED, afterCrash = false, "last")
    @Test fun `it fits without a crash`() = assertFits(FakeReports.NOTHING_CRASHED, afterCrash = false, "none")
}
