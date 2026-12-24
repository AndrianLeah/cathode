package io.github.andrianleah.cathode.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithTag
import io.github.andrianleah.cathode.core.designsystem.component.Rail
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.designsystem.theme.WithLanguage
import io.github.andrianleah.cathode.core.model.Account
import io.github.andrianleah.cathode.core.model.AppVersion
import io.github.andrianleah.cathode.core.model.Language
import io.github.andrianleah.cathode.core.model.SegmentKind
import io.github.andrianleah.cathode.core.testing.AccountSamples.maya
import io.github.andrianleah.cathode.core.testing.FakeAccounts
import io.github.andrianleah.cathode.core.testing.FakeSettings
import io.github.andrianleah.cathode.core.testing.RailSamples
import io.github.andrianleah.cathode.core.testing.TvRule
import io.github.andrianleah.cathode.core.testing.assertFits
import io.github.andrianleah.cathode.core.testing.assertWhole
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale

/** Settings in every language Cathode speaks. */
@RunWith(RobolectricTestRunner::class)
class LanguagesTest {
    @get:Rule val tv = TvRule()

    private var speaks by mutableStateOf(Locale.ENGLISH)
    private val settings = FakeSettings(skipped = setOf(SegmentKind.Sponsor, SegmentKind.SelfPromotion))

    private fun show(page: @Composable () -> Unit) = tv.show {
        CathodeTheme {
            WithLanguage(speaks) { page() }
            Rail(RailSamples.german, selected = RailSamples.german.lastIndex, open = false, onSelect = {})
        }
    }

    private fun showSettings(vararg accounts: Account) =
        show { SettingsPage(settings, FakeAccounts(*accounts), AppVersion("0.1.0"), onAccounts = {}, onSkipping = {}) }

    private fun assertRowsFit(rows: Int) = repeat(rows) { row ->
        if (row > 0) tv.press(Key.DirectionDown)
        tv.settle()
        tv.assertFits { speaks = it }
    }

    @Test
    fun `every row fits, and what stands beside it`() {
        showSettings(maya)
        assertRowsFit(5)
    }

    @Test
    fun `so does what signing in is for`() {
        showSettings()
        assertRowsFit(1)
    }

    @Test
    fun `so does every kind of part`() {
        show { SkippingPage(settings) }
        assertRowsFit(7)
    }

    @Test
    fun `each language's own name is whole, also as the chosen one`() {
        showSettings(maya)
        tv.press(Key.DirectionDown)
        for (language in Language.entries) {
            tv.compose.runOnIdle { settings.language.value = language }
            tv.press(Key.DirectionRight)
            tv.settle()
            tv.compose.onNodeWithTag("language $language").assertIsFocused()
            tv.assertWhole()
            tv.back()
        }
        settings.language.value = Language.Device
        tv.press(Key.DirectionRight)
        tv.settle()
        tv.assertFits { speaks = it }
    }

    @Test
    fun `in German it is draft 08`() {
        speaks = Locale.GERMAN
        settings.language.value = Language.German
        showSettings(maya)
        tv.press(Key.DirectionDown)
        tv.settle()
        tv.savePicture("languages-in-German")
        tv.press(Key.DirectionDown, times = 2)
        tv.settle()
        tv.savePicture("08-in-German")
    }

    @Test
    fun `and so it is in Russian`() {
        speaks = Locale.forLanguageTag("ru")
        settings.language.value = Language.Russian
        showSettings(maya)
        tv.press(Key.DirectionDown)
        tv.settle()
        tv.savePicture("languages-in-Russian")
        tv.press(Key.DirectionDown, times = 2)
        tv.settle()
        tv.savePicture("skipping-in-Russian")
    }
}
