package io.github.andrianleah.cathode.feature.account

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.designsystem.theme.WithLanguage
import io.github.andrianleah.cathode.core.testing.AccountSamples
import io.github.andrianleah.cathode.core.testing.AccountSamples.livingRoom
import io.github.andrianleah.cathode.core.testing.AccountSamples.maya
import io.github.andrianleah.cathode.core.testing.FakeAccounts
import io.github.andrianleah.cathode.core.testing.TvRule
import io.github.andrianleah.cathode.core.testing.assertFits
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale

/** Signing in, and the accounts, in every language Cathode speaks. */
@RunWith(RobolectricTestRunner::class)
class LanguagesTest {
    @get:Rule val tv = TvRule()

    private var speaks by mutableStateOf(Locale.ENGLISH)

    private fun show(page: @Composable () -> Unit) = tv.show { CathodeTheme { WithLanguage(speaks) { page() } } }

    private fun assertFits() = tv.assertFits { speaks = it }

    /** What shows, in the two languages with the longest words. */
    private fun save(name: String) = listOf("de", "ru").forEach {
        speaks = Locale.forLanguageTag(it)
        tv.compose.mainClock.advanceTimeBy(1_000)
        tv.savePicture("$name-$it")
    }

    @Test
    fun `signing in fits, before the code and with it`() {
        tv.compose.mainClock.autoAdvance = false // What waits turns for ever.
        var state by mutableStateOf<SignInState>(SignInState.Asking)
        show { SignInPage(state, onTryAgain = {}, onLeave = {}) }
        assertFits()

        state = SignInState.Code(AccountSamples.code)
        tv.compose.mainClock.advanceTimeBy(1_000)
        assertFits()
        save("sign-in")

        listOf(SignInState.Offline, SignInState.Failed).forEach {
            state = it
            assertFits()
        }
    }

    @Test
    fun `the accounts fit, and the question before one goes`() {
        val accounts = FakeAccounts(maya, livingRoom)
        show { AccountsPage(remember { AccountsViewModel(accounts) }, onAdd = {}, onClose = {}) }
        tv.press(Key.DirectionDown)
        assertFits()
        save("accounts")
        speaks = Locale.ENGLISH

        tv.press(Key.DirectionCenter)
        tv.compose.mainClock.advanceTimeBy(1_000)
        assertFits()
        save("the-question")
    }
}
