package io.github.andrianleah.cathode.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.input.key.Key
import io.github.andrianleah.cathode.core.designsystem.component.Rail
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.model.Account
import io.github.andrianleah.cathode.core.model.Linking
import io.github.andrianleah.cathode.core.model.SegmentKind
import io.github.andrianleah.cathode.core.model.UpdateState
import io.github.andrianleah.cathode.core.model.WakePermission
import io.github.andrianleah.cathode.core.testing.AccountSamples.maya
import io.github.andrianleah.cathode.core.testing.FakeAccounts
import io.github.andrianleah.cathode.core.testing.FakeCasting
import io.github.andrianleah.cathode.core.testing.FakeReports
import io.github.andrianleah.cathode.core.testing.FakeSettings
import io.github.andrianleah.cathode.core.testing.FakeUpdates
import io.github.andrianleah.cathode.core.testing.RailSamples
import io.github.andrianleah.cathode.core.testing.TvRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The States page's "Settings, in other moments" and "Casting and updates, in other moments", saved for scripts/compare-pictures.py. */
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

    private fun showSettings(
        settings: FakeSettings = FakeSettings(), account: Account? = maya,
        casting: FakeCasting = FakeCasting(), updates: FakeUpdates = FakeUpdates(),
    ) {
        val accounts = FakeAccounts(*listOfNotNull(account).toTypedArray())
        show(account) { Page(settings, accounts, casting, updates) }
    }

    /** The page as what waits turns, whose first shape is the drawings': the clock stands from [since] on. */
    private fun saveTurning(name: String, since: () -> Unit) {
        tv.compose.mainClock.autoAdvance = false
        since()
        tv.compose.mainClock.advanceTimeBy(600)
        tv.savePicture(name)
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
        save("01-Compact-cards-off", down = 1)
        save("07-About", down = 6)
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
    fun `linking a phone`() {
        val casting = FakeCasting()
        showSettings(casting = casting)
        save("01-link-a-phone-nothing-linked", down = 4)
        saveTurning("02-link-a-phone-the-code-on-its-way") { tv.press(Key.DirectionCenter) }
        saveTurning("04-link-a-phone-the-code") { casting.links.tryEmit(Linking.Code("482 917 306 554")) }
        saveTurning("05-link-a-phone-a-phone-has-come") { casting.links.tryEmit(Linking.Linked) }
        saveTurning("06-link-a-phone-linked") { tv.press(Key.DirectionCenter) }
        tv.press(Key.DirectionCenter)
        tv.settle()
        saveTurning("07-link-a-phone-another-or-none") { casting.links.tryEmit(Linking.Code("482 917 306 554")) }
    }

    @Test
    fun `no code came`() {
        val casting = FakeCasting()
        showSettings(casting = casting)
        tv.press(Key.DirectionDown, times = 4)
        saveTurning("03-link-a-phone-no-code-came") {
            tv.press(Key.DirectionCenter)
            tv.settle()
            casting.fail()
        }
    }

    @Test
    fun `waking up for a cast`() {
        val casting = FakeCasting()
        showSettings(casting = casting)
        save("08-wake-up-for-a-cast-nothing-linked", down = 5)
        tv.compose.runOnIdle { casting.linked.value = true }
        tv.press(Key.DirectionCenter)
        save("09-wake-up-for-a-cast-on", down = 0)
    }

    @Test
    fun `waking up on a TV that cannot`() {
        showSettings(casting = FakeCasting(linked = true, permission = WakePermission.Unavailable))
        save("10-wake-up-for-a-cast-not-on-this-tv", down = 5)
    }

    @Test
    fun `waking up has to be allowed first`() {
        showSettings(casting = FakeCasting(linked = true, permission = WakePermission.Missing))
        save("wake-up-for-a-cast-not-allowed-yet", down = 5)
        tv.press(Key.DirectionCenter)
        save("30-settings-cast-wake-up", down = 0)
    }

    @Test
    fun `looking for a new version`() {
        val updates = FakeUpdates()
        showSettings(updates = updates)
        save("11-updates", down = 6)
        saveTurning("12-updates-looking") { updates.state.value = UpdateState.Looking }
        saveTurning("13-updates-none") { updates.state.value = UpdateState.UpToDate }
        saveTurning("14-updates-no-answer") { updates.state.value = UpdateState.NoAnswer }
    }

    @Test
    fun `reporting a problem, with a crash to report`() {
        show { Page(reports = FakeReports(last = FakeReports.CRASHED)) }
        save("settings-report-a-problem", down = 7)
    }

    @Test
    fun `what to skip`() {
        show { SkippingPage(FakeSettings(skipped = setOf(SegmentKind.Sponsor, SegmentKind.SelfPromotion))) }
        save("06-what-to-skip", down = 1)
    }
}
