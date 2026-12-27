package io.github.andrianleah.cathode.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isFocused
import io.github.andrianleah.cathode.core.model.Accounts
import io.github.andrianleah.cathode.core.model.AppVersion
import io.github.andrianleah.cathode.core.model.Casting
import io.github.andrianleah.cathode.core.model.Reports
import io.github.andrianleah.cathode.core.model.Settings
import io.github.andrianleah.cathode.core.model.Updates
import io.github.andrianleah.cathode.core.testing.AccountSamples.maya
import io.github.andrianleah.cathode.core.testing.FakeAccounts
import io.github.andrianleah.cathode.core.testing.FakeCasting
import io.github.andrianleah.cathode.core.testing.FakeReports
import io.github.andrianleah.cathode.core.testing.FakeSettings
import io.github.andrianleah.cathode.core.testing.FakeUpdates
import io.github.andrianleah.cathode.core.testing.TvRule

/** The page as the drawings have it, but for what a test is about. */
@Composable
internal fun Page(
    settings: Settings = remember { FakeSettings() },
    accounts: Accounts = remember { FakeAccounts(maya) },
    casting: Casting = remember { FakeCasting() },
    updates: Updates = remember { FakeUpdates() },
    reports: Reports = remember { FakeReports() },
    version: String = "1.0",
    onOpen: (String) -> Unit = {},
) = SettingsPage(
    settings, accounts, casting, updates, reports, AppVersion(version),
    onAccounts = { onOpen("accounts") }, onSkipping = { onOpen("skipping") }, onReport = { onOpen("report") },
)

/** Waits until what is made ahead is out of sight: for its first second it is drawn, though nobody sees it. */
internal fun TvRule.settle() {
    compose.mainClock.advanceTimeBy(1_500)
    compose.waitForIdle()
}

/** What has the focus, by what it says. */
internal fun TvRule.focused(): String = compose.onNode(isFocused()).fetchSemanticsNode().config.run {
    getOrNull(SemanticsProperties.ContentDescription)?.joinToString() ?: getOrNull(SemanticsProperties.Text).orEmpty().joinToString()
}

/** What stands beside the rows, once the one before has gone. */
internal fun TvRule.beside(): List<String> {
    settle()
    return placed(hasAnyAncestor(hasTestTag("pane")) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Text))
        .map { it.config[SemanticsProperties.Text].single().text }
}
