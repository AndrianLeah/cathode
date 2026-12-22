package io.github.andrianleah.cathode.core.feed

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.model.AccountsState
import io.github.andrianleah.cathode.core.testing.AccountSamples.maya
import io.github.andrianleah.cathode.core.testing.TvRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import io.github.andrianleah.cathode.core.designsystem.R as Icons

@RunWith(RobolectricTestRunner::class)
class WithAccountTest {
    @get:Rule val tv = TvRule()

    private var signIns = 0

    private fun show(state: AccountsState) = tv.show {
        CathodeTheme {
            WithAccount(state, "Sign in to see your lists", "They show up here.", Icons.drawable.symbol_history, { signIns++ }) {
                Box(Modifier.size(1.dp).focusable().testTag("content"))
            }
        }
    }

    private fun assertAsks(title: String, body: String) {
        tv.compose.onNodeWithTag("content").assertDoesNotExist()
        tv.compose.onNodeWithText(title).assertExists()
        tv.compose.onNodeWithText(body).assertExists()
        tv.compose.onNodeWithTag("action").assertIsFocused()
        tv.press(Key.DirectionCenter)
        assertEquals(1, signIns)
    }

    @Test
    fun `with somebody signed in it shows the page`() {
        show(AccountsState.Known(listOf(maya), maya))
        tv.compose.onNodeWithTag("content").assertExists()
    }

    @Test
    fun `with nobody it says what signing in would show`() {
        show(AccountsState.Known(emptyList(), null))
        assertAsks("Sign in to see your lists", "They show up here.")
    }

    @Test
    fun `with a sign-in that no longer works it says whose, and why`() {
        show(AccountsState.Known(listOf(maya), maya, expired = true))
        assertAsks("Sign in again", "Maya's sign-in no longer works. That happens when a password changes.")
    }

    @Test
    fun `until it is known who is signed in it shows neither`() {
        show(AccountsState.Reading)
        tv.compose.onNodeWithTag("content").assertDoesNotExist()
        tv.compose.onNodeWithText("Sign in to see your lists").assertDoesNotExist()
    }
}
