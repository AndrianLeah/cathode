package io.github.andrianleah.cathode.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import io.github.andrianleah.cathode.core.designsystem.component.Rail
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.designsystem.theme.WithLanguage
import io.github.andrianleah.cathode.core.model.Account
import io.github.andrianleah.cathode.core.model.Language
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
import io.github.andrianleah.cathode.core.testing.assertFits
import io.github.andrianleah.cathode.core.testing.assertWhole
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale
import kotlin.test.assertTrue

/** Settings in every language Cathode speaks. */
@RunWith(RobolectricTestRunner::class)
class LanguagesTest {
    @get:Rule val tv = TvRule()

    private var speaks by mutableStateOf(Locale.ENGLISH)
    private val settings = FakeSettings(skipped = setOf(SegmentKind.Sponsor, SegmentKind.SelfPromotion))
    private var casting = FakeCasting()
    private val updates = FakeUpdates()
    private val reports = FakeReports(last = FakeReports.CRASHED)

    private fun show(page: @Composable () -> Unit) = tv.show {
        CathodeTheme {
            WithLanguage(speaks) { page() }
            Rail(RailSamples.german, selected = RailSamples.german.lastIndex, open = false, onSelect = {})
        }
    }

    private fun showSettings(vararg accounts: Account) =
        show { Page(settings, FakeAccounts(*accounts), casting, updates, reports) }

    private fun assertRowsFit(rows: Int) = repeat(rows) { row ->
        if (row > 0) tv.press(Key.DirectionDown)
        tv.settle()
        tv.assertFits { speaks = it }
    }

    @Test
    fun `every row fits, and what stands beside it`() {
        showSettings(maya)
        assertRowsFit(9)
    }

    /** What turns while it waits never ends, so from here on the clock goes only as far as it is told. */
    private fun assertFitsTurning(since: () -> Unit) {
        tv.compose.mainClock.autoAdvance = false
        since()
        tv.settle()
        tv.assertFits { speaks = it }
    }

    @Test
    fun `so does each step of linking a phone, to its last line`() {
        showSettings(maya)
        tv.press(Key.DirectionDown, times = 4)
        assertFitsTurning { tv.press(Key.DirectionCenter) }
        assertFitsTurning { casting.links.tryEmit(Linking.Code(CODE)) }
        assertFitsTurning { casting.links.tryEmit(Linking.Linked) }
        assertFitsTurning { tv.press(Key.DirectionCenter) }
        assertFitsTurning { tv.press(Key.DirectionCenter) }
        assertFitsTurning { casting.links.tryEmit(Linking.Code(CODE)) } // Now with two buttons.
        for (language in Language.entries.mapNotNull { it.tag }) {
            tv.compose.runOnIdle { speaks = Locale.forLanguageTag(language) }
            tv.settle()
            assertTrue(tv.placed(hasClickAction() and hasAnyAncestor(hasTestTag("pane"))).all { it.boundsInRoot.bottom < 1040f }, language)
        }
        speaks = Locale.ENGLISH
        assertFitsTurning { casting.fail() }
    }

    @Test
    fun `so does each word on waking up`() {
        casting = FakeCasting(linked = true, permission = WakePermission.Missing)
        showSettings(maya)
        tv.press(Key.DirectionDown, times = 5)
        assertRowsFit(1)
        tv.press(Key.DirectionRight)
        assertRowsFit(1)
    }

    @Test
    fun `and once it is allowed`() {
        casting = FakeCasting(linked = true)
        showSettings(maya)
        tv.press(Key.DirectionDown, times = 5)
        assertRowsFit(1)
        tv.press(Key.DirectionCenter)
        assertRowsFit(1)
    }

    @Test
    fun `and where it cannot be`() {
        casting = FakeCasting(linked = true, permission = WakePermission.Unavailable)
        showSettings(maya)
        tv.press(Key.DirectionDown, times = 5)
        assertRowsFit(1)
    }

    @Test
    fun `so does how the look for a new version goes`() {
        showSettings(maya)
        tv.press(Key.DirectionDown, times = 6)
        listOf(UpdateState.Looking, UpdateState.UpToDate, UpdateState.NoAnswer).forEach { assertFitsTurning { updates.state.value = it } }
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

    /** The pane with the most in it, in every language, for a person to look at. */
    @Test
    fun `linking in German is drawing 18, and the other languages beside it`() {
        settings.language.value = Language.German
        showSettings(maya.copy(name = "Wohnzimmer"))
        settings.skipped.value = emptySet()
        speaks = Locale.GERMAN
        tv.press(Key.DirectionDown, times = 4)
        tv.compose.mainClock.autoAdvance = false
        tv.press(Key.DirectionCenter)
        tv.settle()
        casting.links.tryEmit(Linking.Code(CODE))
        tv.compose.mainClock.advanceTimeBy(600)
        tv.savePicture("18-in-german")
        for (language in Language.entries.mapNotNull { it.tag }) {
            speaks = Locale.forLanguageTag(language)
            tv.settle()
            tv.savePicture("language-$language-link")
        }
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

    private companion object {
        const val CODE = "482 917 306 554"
    }
}
