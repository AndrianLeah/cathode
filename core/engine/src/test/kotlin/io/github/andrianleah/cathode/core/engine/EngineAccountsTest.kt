package io.github.andrianleah.cathode.core.engine

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.liskovsoft.googlecommon.service.oauth.YouTubeAccount as StoredAccount
import com.liskovsoft.mediaserviceinterfaces.SignInService
import com.liskovsoft.sharedutils.helpers.Helpers
import com.liskovsoft.smartyoutubetv2.common.app.presenters.base.BasePresenter
import com.liskovsoft.smartyoutubetv2.common.app.views.SignInView
import io.github.andrianleah.cathode.core.model.Account
import io.github.andrianleah.cathode.core.model.AccountsState
import io.github.andrianleah.cathode.core.model.SignInCode
import io.reactivex.Observable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog
import java.lang.ref.WeakReference
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class EngineAccountsTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val engine = FakeEngine()
    private val presenter = FakePresenter(app)
    private var stored: String? = null
    private var ahead: (AccountsState.Known) -> Unit = {}
    private var renewed = 0

    /** The engine's own service, as far as accounts go: it listens weakly, and one of its accounts at most is in use. */
    private class FakeEngine : SignInService {
        val signedIn = mutableListOf<EngineAccount>()
        var used: EngineAccount? = null
        var header = true
        val calledOnMain = mutableListOf<Boolean>()
        private val listeners = mutableListOf<WeakReference<SignInService.OnAccountChange>>()

        fun put(vararg accounts: EngineAccount, used: EngineAccount? = accounts.firstOrNull()) {
            signedIn.clear()
            signedIn += accounts
            this.used = used
        }

        fun tellChange() = listeners.forEach { it.get()?.onAccountChanged(used) }

        override fun isSigned() = used != null
        override fun getAccounts(): List<EngineAccount> = signedIn
        override fun getSelectedAccount() = used
        override fun printDebugInfo() = "name=ok;header=${if (header) "ok" else "none"};token=ok"
        override fun signInObserve(): Observable<String> = Observable.never()
        override fun addOnAccountChange(listener: SignInService.OnAccountChange) {
            listeners += WeakReference(listener)
        }

        override fun selectAccount(account: EngineAccount?) = changing { used = account }
        override fun removeAccount(account: EngineAccount) = changing {
            signedIn -= account
            if (used == account) used = null
        }

        private fun changing(change: () -> Unit) {
            calledOnMain += Looper.myLooper() == Looper.getMainLooper()
            change()
            tellChange()
        }
    }

    /** As the engine's: it keeps its screen only while the screen's activity lives. */
    private class FakePresenter(context: Context) : BasePresenter<SignInView>(context) {
        var asked = 0
        var ended = 0

        override fun onViewInitialized() {
            super.onViewInitialized()
            asked++
        }

        override fun onViewDestroyed() {
            super.onViewDestroyed()
            ended++
        }

        fun code(code: String) =
            view.showCode(code, "https://service.example/activate", "https://service.example/qr/${code.replace(' ', '-')}")

        fun fail() = view.showCode("the device's secret", "")
        fun finish() = view.close()
    }

    private fun account(
        name: String? = "Maya",
        email: String? = "maya@example.com",
        page: String? = null,
        picture: String? = null,
    ): EngineAccount =
        StoredAccount.from(Helpers.mergeData(0, name, picture, false, "token $name $page", email, true, page, name))

    private fun TestScope.accounts() = EngineAccounts(app, { engine }, { stored }, { presenter }, { renewed++ }, backgroundScope) { ahead(it) }
    private fun known(accounts: EngineAccounts) = assertIs<AccountsState.Known>(accounts.state.value)
    private fun AccountsState.Known.names() = all.map(Account::name)

    @BeforeTest
    fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun mainAgain() = Dispatchers.resetMain()

    @Test
    fun `who is signed in is not known until the engine has read what it keeps`() = runTest {
        stored = "two accounts"
        val accounts = accounts()
        advanceTimeBy(500)
        assertEquals(AccountsState.Reading, accounts.state.value)

        engine.put(account("Maya"), account("Living room", "living@example.com"))
        advanceTimeBy(21)

        assertEquals(listOf("Maya", "Living room"), known(accounts).names())
        assertEquals("Maya", known(accounts).current?.name)
        assertFalse(known(accounts).expired)
    }

    @Test
    fun `with nothing kept nobody is signed in, at once`() = runTest {
        val accounts = accounts()
        runCurrent()
        assertEquals(AccountsState.Known(emptyList(), null), accounts.state.value)
    }

    @Test
    fun `what the engine cannot read is waited for two seconds at most`() = runTest {
        stored = "broken"
        val accounts = accounts()
        advanceTimeBy(2_001)
        assertEquals(AccountsState.Known(emptyList(), null), accounts.state.value)
    }

    @Test
    fun `an account is shown by its name, or else its address, or else not at all`() = runTest {
        engine.put(
            account("Maya", picture = "https://service.example/maya.jpg"),
            account(null, "living@example.com"),
            account(" ", null),
        )
        val accounts = accounts()
        runCurrent()

        val (maya, living) = known(accounts).all
        assertEquals("maya@example.com" to "https://service.example/maya.jpg", maya.address to maya.pictureUrl)
        assertEquals("living@example.com" to null, living.name to living.address)
        assertEquals(2, known(accounts).all.size)
    }

    @Test
    fun `an account keeps its id when its name or picture changes, and does not say in it who it is`() = runTest {
        engine.put(account("Maya", picture = "a"), account("Maya's channel", page = "77"))
        val accounts = accounts()
        runCurrent()
        val (maya, channel) = known(accounts).all

        engine.put(account("Maya B.", picture = "b"), account("Maya's channel", page = "77"))
        engine.tellChange()

        assertEquals(listOf(maya.id, channel.id), known(accounts).all.map { it.id })
        assertNotEquals(maya.id, channel.id)
        assertTrue(Regex("[0-9a-f]{16}").matches(maya.id))
    }

    @Test
    fun `an account whose sign-in is not here any more neither shows nor comes into use`() = runTest {
        // Once a start, the engine adds back every account that the service has for a sign-in, the removed ones too.
        val removed = (account("Maya's channel", page = "77") as StoredAccount).apply { setRefreshToken(null) }
        engine.put(account("Maya"), removed, account("Guest", "guest@example.com"))
        val accounts = accounts()
        runCurrent()
        assertEquals(listOf("Maya", "Guest"), known(accounts).names())

        accounts.remove(known(accounts).all[0])

        assertEquals("Guest", known(accounts).current?.name)
    }

    @Test
    fun `before anything is asked for, the accounts are read, and only as somebody is the sign-in renewed`() = runTest {
        stored = "an account"
        val accounts = accounts()
        val known = async { accounts.session.known() }
        val ready = async { accounts.session.ready() }
        runCurrent()
        assertFalse(known.isCompleted)
        assertEquals(0, renewed)

        engine.put(account("Maya"))
        known.await()
        ready.await()

        assertEquals(1, renewed)
    }

    @Test
    fun `who is about to be shown is said ahead, before anybody else hears of it`() = runTest {
        engine.put(account("Maya"), account("Guest", "guest@example.com"))
        lateinit var accounts: EngineAccounts
        val said = mutableListOf<Pair<String?, String?>>()
        ahead = { next -> said += next.current?.name to (accounts.state.value as? AccountsState.Known)?.current?.name }
        accounts = accounts()
        runCurrent()

        accounts.choose(known(accounts).all[1])

        assertEquals("Maya" to null, said.first())
        assertEquals("Guest" to "Maya", said.first { it.first == "Guest" })
    }

    @Test
    fun `the engine keeps telling who is signed in`() = runTest {
        val accounts = accounts()
        runCurrent()
        System.gc()

        engine.put(account("Maya"))
        engine.tellChange()

        assertEquals("Maya", known(accounts).current?.name)
    }

    @Test
    fun `choosing and removing are kept off the main thread, which the engine would hold over the network`() = runTest {
        engine.put(account("Maya"), account("Living room", "living@example.com"), account("Guest", "guest@example.com"))
        val accounts = accounts()
        runCurrent()

        accounts.choose(known(accounts).all[1])
        assertEquals("Living room", known(accounts).current?.name)
        accounts.remove(known(accounts).all[1])

        assertEquals(listOf("Maya", "Guest"), known(accounts).names())
        assertEquals("Maya", known(accounts).current?.name)
        assertTrue(engine.calledOnMain.none { it })
    }

    @Test
    fun `removing the account in use never shows nobody signed in while another one is left`() = runTest {
        engine.put(account("Maya"), account("Guest", "guest@example.com"))
        val accounts = accounts()
        runCurrent()
        val seen = mutableListOf<String?>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            accounts.state.collect { seen += (it as AccountsState.Known).current?.name }
        }

        accounts.remove(known(accounts).all[0])
        runCurrent()

        assertEquals(listOf("Maya", "Guest"), seen.distinct())
    }

    @Test
    fun `removing another account leaves the one in use, and removing the last leaves nobody`() = runTest {
        engine.put(account("Maya"), account("Guest", "guest@example.com"))
        val accounts = accounts()
        runCurrent()

        accounts.remove(known(accounts).all[1])
        assertEquals("Maya", known(accounts).current?.name)
        accounts.remove(known(accounts).all[0])
        assertEquals(AccountsState.Known(emptyList(), null), known(accounts))
    }

    @Test
    fun `a sign-in the service refuses is put aside, and that account must sign in again`() = runTest {
        engine.put(account("Maya"), account("Guest", "guest@example.com"))
        val accounts = accounts()
        runCurrent()

        assertTrue(accounts.session.putAside(IllegalStateException("AuthError: invalid_grant")))

        assertNull(engine.used)
        assertTrue(known(accounts).expired)
        assertEquals("Maya", known(accounts).current?.name)
        // Also at the next start.
        val again = accounts()
        runCurrent()
        assertEquals(known(accounts), known(again))
        // Until it signs in, or another one is chosen.
        engine.used = engine.signedIn[1]
        engine.tellChange()
        assertEquals("Guest" to false, known(again).run { current?.name to expired })
        engine.used = null
        engine.tellChange()
        assertNull(known(again).current)
    }

    @Test
    fun `any other error leaves the sign-in alone`() = runTest {
        engine.put(account("Maya"))
        val accounts = accounts()
        runCurrent()

        assertFalse(accounts.session.putAside(IllegalStateException(java.io.IOException("timeout"))))
        assertFalse(accounts.session.putAside(NullPointerException()))

        assertFalse(known(accounts).expired)
        assertEquals("Maya", engine.used?.name)
    }

    @Test
    fun `an answer as to nobody is an error when somebody is signed in`() = runTest {
        engine.put(account("Maya"))
        val accounts = accounts()
        runCurrent()

        accounts.session.onAnswer()
        engine.header = false
        assertFailsWith<IllegalStateException> { accounts.session.onAnswer() }
        engine.used = null
        accounts.session.onAnswer()
    }

    @Test
    fun `an answer brings the names the engine has renewed on its own`() = runTest {
        engine.put(account("Maya"))
        val accounts = accounts()
        runCurrent()

        engine.put(account("Maya B."))
        accounts.session.onAnswer()

        assertEquals("Maya B.", known(accounts).current?.name)
    }

    /** The codes of a sign-in, collected as a page on screen would. */
    private inner class SigningIn(scope: TestScope, accounts: EngineAccounts) {
        val codes = mutableListOf<SignInCode>()
        val result = scope.backgroundScope.async(UnconfinedTestDispatcher(scope.testScheduler)) {
            runCatching { accounts.signIn().collect { codes += it } }
        }
    }

    private fun screen() = Robolectric.buildActivity(Activity::class.java).setup()

    @Test
    fun `signing in shows the engine's code and ends when someone has signed in`() = runTest {
        val accounts = accounts()
        screen()
        val signingIn = SigningIn(this, accounts)
        System.gc()

        presenter.code("KVQ TMB RWX")
        assertEquals(
            SignInCode("KVQ-TMB-RWX", "service.example/activate", "https://service.example/qr/KVQ-TMB-RWX"),
            signingIn.codes.single(),
        )
        engine.put(account("Maya"))
        presenter.finish()

        assertTrue(signingIn.result.await().isSuccess)
        assertEquals("Maya", known(accounts).current?.name)
        assertEquals(1, presenter.ended)
    }

    @Test
    fun `a sign-in that brings no account fails`() = runTest {
        val accounts = accounts()
        screen()
        val signingIn = SigningIn(this, accounts)
        presenter.code("KVQ TMB RWX")
        presenter.finish()
        assertTrue(signingIn.result.await().isFailure)
    }

    @Test
    fun `leaving the page stops the asking`() = runTest {
        val accounts = accounts()
        screen()
        val signingIn = SigningIn(this, accounts)
        presenter.code("KVQ TMB RWX")

        signingIn.result.cancel()

        assertEquals(1, presenter.ended)
    }

    @Test
    fun `when a code runs out a new one is asked for, once each time`() = runTest {
        val accounts = accounts()
        screen()
        val signingIn = SigningIn(this, accounts)

        presenter.code("KVQ TMB RWX")
        presenter.fail()
        assertEquals(2, presenter.asked)
        presenter.code("AAA BBB CCC")
        assertEquals(listOf("KVQ-TMB-RWX", "AAA-BBB-CCC"), signingIn.codes.map { it.code })

        presenter.fail()
        presenter.fail()
        assertTrue(signingIn.result.await().isFailure)
        assertEquals(3, presenter.asked)
    }

    @Test
    fun `a new code comes before the engine gives the old one up, which it would write in the log`() = runTest {
        val accounts = accounts()
        screen()
        SigningIn(this, accounts)
        presenter.code("KVQ TMB RWX")

        advanceTimeBy(9.minutes)
        assertEquals(1, presenter.asked)
        advanceTimeBy(1.minutes)
        assertEquals(2, presenter.asked)

        // None is asked for on top of one that is on its way.
        advanceTimeBy(20.minutes)
        assertEquals(2, presenter.asked)
        presenter.code("AAA BBB CCC")
        advanceTimeBy(10.minutes)
        assertEquals(3, presenter.asked)
    }

    @Test
    fun `without a code the sign-in fails, and what the engine said is written nowhere`() = runTest {
        val accounts = accounts()
        screen()
        val signingIn = SigningIn(this, accounts)

        presenter.fail()

        val error = assertIs<IllegalStateException>(signingIn.result.await().exceptionOrNull())
        assertFalse("secret" in error.toString())
        assertTrue(ShadowLog.getLogs().none { "secret" in it.msg.orEmpty() })
    }

    @Test
    fun `a new activity takes over the sign-in that the one before began`() = runTest {
        val accounts = accounts()
        val before = screen()
        val signingIn = SigningIn(this, accounts)
        presenter.code("KVQ TMB RWX")

        before.pause().stop().destroy()
        screen()
        engine.put(account("Maya"))
        presenter.finish()

        assertTrue(signingIn.result.await().isSuccess)
        assertEquals(1, presenter.asked)
    }
}
