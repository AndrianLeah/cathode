package io.github.andrianleah.cathode.feature.account

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.navigation.HomeRoute
import io.github.andrianleah.cathode.core.navigation.SignInRoute
import io.github.andrianleah.cathode.core.testing.AccountSamples
import io.github.andrianleah.cathode.core.testing.FakeAccounts
import io.github.andrianleah.cathode.core.testing.FakeConnection
import io.github.andrianleah.cathode.core.testing.TvRule
import io.github.andrianleah.cathode.core.testing.assertNear
import io.github.andrianleah.cathode.core.testing.scan
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Sign in, opened from another page. The places are those of the letters in drawing 26, in its px. */
@RunWith(RobolectricTestRunner::class)
class SignInPageTest {
    @get:Rule val tv = TvRule()

    private val accounts = FakeAccounts()
    private val connection = FakeConnection()
    private lateinit var navController: NavHostController

    private fun show() {
        tv.compose.mainClock.autoAdvance = false // What waits turns for ever.
        tv.show {
            CathodeTheme {
                navController = rememberNavController()
                NavHost(navController, HomeRoute) {
                    composable<HomeRoute> {
                        val own = remember { FocusRequester() }
                        LaunchedEffect(Unit) { own.requestFocus() }
                        Box(Modifier.size(50.dp).testTag("before").focusRequester(own).focusable())
                    }
                    signInPage(navController) { viewModel { SignInViewModel(accounts, connection) } }
                }
            }
        }
        settle()
        tv.compose.runOnUiThread { navController.navigate(SignInRoute) }
        settle()
    }

    private fun settle() = tv.compose.mainClock.advanceTimeBy(1_000)

    private fun give(code: String = AccountSamples.code.code) {
        accounts.give(AccountSamples.code.copy(code = code))
        settle()
    }

    private fun assertFocused(label: String) = tv.compose.onNodeWithText(label).assertIsFocused().let { }
    private fun assertShown(vararg texts: String) = texts.forEach { tv.compose.onNodeWithText(it).assertIsDisplayed() }
    private fun assertGone(vararg texts: String) = texts.forEach { tv.compose.onNodeWithText(it).assertDoesNotExist() }

    private fun assertBefore() {
        tv.compose.onNodeWithTag("before").assertIsFocused()
        assertGone("Sign in")
        assertEquals(true, navController.currentDestination?.hasRoute<HomeRoute>())
    }

    private fun letters(within: Rect, color: Color = SysColor.onSurface) = tv.drawn(within) { it == color }

    /** What stands where it does with a code and without. */
    private fun assertFrame() {
        assertNear(Rect(178f, 149f, 387f, 209f), letters(Rect(100f, 100f, 1190f, 230f)), 3f)
        assertNear(Rect(176f, 728f, 272f, 824f), tv.bounds("loading"))
        assertNear(Rect(176f, 864f, 336f, 944f), tv.drawn(Rect(100f, 840f, 1190f, 1000f)) { it == SysColor.inverseSurface }, 2f)
        assertFocused("Cancel")
    }

    @Test
    fun `while the code is on its way there is a title, what is awaited and Cancel, where they stay`() {
        show()
        tv.savePicture("sign-in-the-code-on-its-way")
        assertShown("Sign in", "Getting a code")
        assertFrame()
        assertNear(Rect(289f, 764f, 497f, 793f), letters(Rect(280f, 730f, 1190f, 830f), SysColor.onSurfaceVariant), 3f)
        assertGone("Enter this code", "Choose the account to use on this TV", "1", "2", "3")
        assertTrue(runCatching { letters(Rect(100f, 240f, 1920f, 720f)) }.isFailure, "nothing else is drawn")
    }

    @Test
    fun `the code comes with what to do, and a square that brings the phone there`() {
        show()
        give()
        tv.compose.waitUntil(5_000) { runCatching { tv.scan(QR) }.isSuccess }
        tv.savePicture("26-sign-in")

        assertShown(
            "Scan the QR code with your phone, or open\nservice.example/activate", "Enter this code", "KVQ-TMB-RWX",
            "Choose the account to use on this TV", "Waiting for your phone",
        )
        assertGone("Getting a code")
        assertFrame()
        assertNear(Rect(241f, 282f, 851f, 355f), letters(Rect(236f, 240f, 1190f, 380f)), 3f)
        assertNear(Rect(242f, 410f, 453f, 433f), letters(Rect(236f, 384f, 1190f, 460f)), 3f)
        assertNear(Rect(247f, 497f, 1071f, 594f), letters(Rect(180f, 470f, 1190f, 610f)), 4f)
        assertNear(Rect(241f, 650f, 765f, 673f), letters(Rect(236f, 624f, 1190f, 700f)), 3f)
        assertNear(QR, letters(Rect(1150f, 200f, 1900f, 900f)))
        assertEquals(AccountSamples.code.link, tv.scan(QR))
    }

    @Test
    fun `the code fades in where it stands, and Cancel is not made anew`() {
        show()
        accounts.give(AccountSamples.code)
        tv.compose.mainClock.advanceTimeBy(48)
        assertShown("KVQ-TMB-RWX")
        assertTrue(runCatching { letters(Rect(180f, 470f, 1190f, 610f)) }.isFailure, "the code is there at once")

        settle()
        assertNear(Rect(247f, 497f, 1071f, 594f), letters(Rect(180f, 470f, 1190f, 610f)), 4f)
        assertFrame()
    }

    @Test
    fun `a new code takes the place of the old one, and Cancel keeps the focus`() {
        show()
        give()
        give("BBB-CCC-DDD")
        assertShown("BBB-CCC-DDD")
        assertGone("KVQ-TMB-RWX")
        assertFrame()
    }

    @Test
    fun `a code of the widest letters is whole, beside the square`() {
        show()
        give("WWWW-WWWW-WWWW")
        val code = letters(Rect(180f, 470f, 1190f, 610f))
        assertTrue(code.left < 260f && code.right in 1000f..1136f, "$code")
        assertFrame()
    }

    @Test
    fun `offline it says so, and asks by itself when the connection is back`() {
        connection.online.value = false
        show()
        accounts.fail()
        settle()
        assertShown("You're offline")
        assertGone("Sign in", "Cancel")
        assertFocused("Try again")

        connection.online.value = true
        settle()
        assertShown("Getting a code")
        assertFocused("Cancel")
    }

    @Test
    fun `without a code it says that something went wrong, in the middle of the screen, and Try again asks anew`() {
        show()
        accounts.fail()
        settle()
        assertShown("Something went wrong")
        assertEquals(960f, tv.bounds("message shape").center.x, 1f)

        assertFocused("Try again")
        tv.press(Key.DirectionCenter)
        settle()
        assertEquals(2, accounts.asked)
        assertFocused("Cancel")
    }

    @Test
    fun `Cancel and Back go to the page before, once, and nothing is asked any more`() {
        listOf<() -> Unit>({ tv.press(Key.DirectionCenter, times = 2) }, { tv.back() }).forEach { leave ->
            if (accounts.asked == 0) show() else tv.compose.runOnUiThread { navController.navigate(SignInRoute) }
            settle()
            give()
            assertEquals(1, accounts.waiting)

            leave()
            settle()

            assertBefore()
            assertEquals(0, accounts.waiting)
        }
        assertEquals(false, tv.left)
    }

    @Test
    fun `the page goes by itself when the phone has signed in, with the code until it is gone`() {
        show()
        give()
        accounts.finish(AccountSamples.maya)
        tv.compose.mainClock.advanceTimeBy(50)
        assertGone("Getting a code")
        settle()
        assertBefore()
    }

    @Test
    fun `the code is the same when you come back to the app`() {
        show()
        give()
        tv.restore()
        settle()
        assertShown("KVQ-TMB-RWX")
        assertFocused("Cancel")
        assertEquals(1, accounts.asked)
    }

    private companion object {
        val QR = Rect(1200f, 244f, 1792f, 836f)
    }
}
