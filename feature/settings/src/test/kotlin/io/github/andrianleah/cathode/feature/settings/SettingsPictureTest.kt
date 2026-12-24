package io.github.andrianleah.cathode.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.input.key.Key
import io.github.andrianleah.cathode.core.designsystem.component.Rail
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.model.Account
import io.github.andrianleah.cathode.core.model.AppVersion
import io.github.andrianleah.cathode.core.model.SegmentKind
import io.github.andrianleah.cathode.core.testing.AccountSamples.maya
import io.github.andrianleah.cathode.core.testing.FakeAccounts
import io.github.andrianleah.cathode.core.testing.FakeSettings
import io.github.andrianleah.cathode.core.testing.RailSamples
import io.github.andrianleah.cathode.core.testing.TvRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The States page's "Settings, in other moments", saved for scripts/compare-pictures.py. */
@RunWith(RobolectricTestRunner::class)
class SettingsPictureTest {
    @get:Rule val tv = TvRule()

    private fun show(account: Account? = maya, page: @Composable () -> Unit) {
        val items = if (account == null) RailSamples.english else RailSamples.signedIn
        tv.show {
            CathodeTheme {
                page()
                Rail(items, selected = items.lastIndex, open = false, onSelect = {})
            }
        }
    }

    private fun showSettings(settings: FakeSettings = FakeSettings(), account: Account? = maya) {
        val accounts = FakeAccounts(*listOfNotNull(account).toTypedArray())
        show(account) { SettingsPage(settings, accounts, AppVersion("0.1.0"), onAccounts = {}, onSkipping = {}) }
    }

    private fun save(name: String, down: Int) {
        tv.press(Key.DirectionDown, down)
        tv.settle()
        tv.savePicture(name)
    }

    @Test
    fun `each row, with nothing set`() {
        showSettings()
        save("02-Accounts", down = 0)
        save("04-the-devices-language", down = 1)
        save("01-Compact-home-off", down = 1)
        save("07-About", down = 2)
    }

    @Test
    fun `two kinds of part are skipped`() {
        showSettings(FakeSettings(skipped = setOf(SegmentKind.Sponsor, SegmentKind.SelfPromotion)))
        save("05-Skip-automatically", down = 3)
    }

    @Test
    fun `nobody signed in`() {
        showSettings(account = null)
        save("03-nobody-signed-in", down = 0)
    }

    @Test
    fun `what to skip`() {
        show { SkippingPage(FakeSettings(skipped = setOf(SegmentKind.Sponsor, SegmentKind.SelfPromotion))) }
        save("06-what-to-skip", down = 1)
    }
}
