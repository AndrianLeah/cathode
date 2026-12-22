package io.github.andrianleah.cathode.feature.account

import io.github.andrianleah.cathode.core.testing.AccountSamples
import io.github.andrianleah.cathode.core.testing.FakeAccounts
import io.github.andrianleah.cathode.core.testing.FakeConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class SignInViewModelTest {
    private val accounts = FakeAccounts()
    private val connection = FakeConnection()
    private val page by lazy { SignInViewModel(accounts, connection) }
    private val state get() = page.state.value

    @Before fun runAtOnce() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun runAsBefore() = Dispatchers.resetMain()

    @Test
    fun `it asks for a code, has each one that comes, and is done when the phone has signed in`() {
        assertEquals(SignInState.Asking, state)

        accounts.give(AccountSamples.code)
        assertEquals(SignInState.Code(AccountSamples.code), state)

        val next = AccountSamples.code.copy(code = "BBB-CCC-DDD")
        accounts.give(next)
        assertEquals(SignInState.Code(next), state)

        accounts.finish(AccountSamples.maya)
        assertEquals(SignInState.Done(next), state)
        assertEquals(1, accounts.asked)
        assertEquals(0, accounts.waiting)
    }

    @Test
    fun `without a code it says so, and asks once more when told to`() {
        assertEquals(SignInState.Asking, state)
        accounts.fail()
        assertEquals(SignInState.Failed, state)
        assertEquals(1, accounts.asked)

        page.ask()
        assertEquals(SignInState.Asking, state)
        assertEquals(2, accounts.asked)

        page.ask()
        assertEquals(3, accounts.asked)
        assertEquals(1, accounts.waiting)
    }

    @Test
    fun `with the network gone, before a code or while the phone is at it, it says so and asks again once it is back`() {
        listOf<() -> Unit>({}, { accounts.give(AccountSamples.code) }).forEach { before ->
            page.ask()
            val asked = accounts.asked
            before()
            connection.online.value = false
            accounts.fail()
            assertEquals(SignInState.Offline, state)
            assertEquals(asked, accounts.asked)

            connection.online.value = true
            assertEquals(SignInState.Asking, state)
            assertEquals(asked + 1, accounts.asked)
        }
    }

    @Test
    fun `what went wrong is logged without its words, which could have the code in them`() {
        assertEquals(SignInState.Asking, state)
        accounts.fail()
        val said = ShadowLog.getLogs().filter { it.tag == "CathodeAccount" }
        assertEquals(1, said.size)
        assertTrue("IllegalStateException" in said[0].msg && FakeAccounts.NO_CODE !in said[0].msg, said[0].msg)
        assertEquals(null, said[0].throwable)
    }
}
