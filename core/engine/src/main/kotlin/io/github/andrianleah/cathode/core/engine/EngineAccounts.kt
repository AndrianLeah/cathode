package io.github.andrianleah.cathode.core.engine

import android.app.Activity
import android.app.Application
import android.content.Context
import androidx.core.content.edit
import com.liskovsoft.googlecommon.service.oauth.YouTubeAccount as StoredAccount
import com.liskovsoft.mediaserviceinterfaces.SignInService
import com.liskovsoft.sharedutils.prefs.GlobalPreferences
import com.liskovsoft.smartyoutubetv2.common.app.presenters.YTSignInPresenter
import com.liskovsoft.smartyoutubetv2.common.app.presenters.interfaces.Presenter
import com.liskovsoft.smartyoutubetv2.common.app.views.SignInView
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager
import com.liskovsoft.youtubeapi.service.YouTubeSignInService as EngineSignIn
import io.github.andrianleah.cathode.core.model.Account
import io.github.andrianleah.cathode.core.model.Accounts
import io.github.andrianleah.cathode.core.model.AccountsState
import io.github.andrianleah.cathode.core.model.SignInCode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.security.MessageDigest

/** An account as the engine keeps it, with its sign-in. */
internal typealias EngineAccount = com.liskovsoft.mediaserviceinterfaces.oauth.Account

/** What the feeds must know of who is signed in. */
internal interface Session {
    /** Waits until the engine has read its accounts: before, it knows of nobody, and of nothing that is somebody's. */
    suspend fun known()

    /**
     * To call off the main thread before each request made as who is signed in. Waits until they are [known], and renews
     * the sign-in in use if it has run out, as it does after an hour: the engine does so by itself before most of its
     * requests, but not before those for a channel's videos or a mix. Throws when it cannot be renewed.
     */
    suspend fun ready()

    /**
     * Whether [error] says that the service no longer takes the sign-in in use. That one is then put aside, so that what
     * is asked for next comes as to nobody, and its account must sign in again.
     */
    suspend fun putAside(error: Throwable): Boolean

    /**
     * To call when the service has answered. Throws if it answered as to nobody though somebody is signed in, as when the
     * sign-in could not be renewed for a moment: their page would look empty.
     */
    fun onAnswer()
}

/**
 * The engine's accounts. Create it once the engine is installed ([EngineSetup]) and before the first activity shows: the
 * engine's sign-in needs one, and this is how it is known. [before] hears of each new state before anybody else does.
 */
class EngineAccounts internal constructor(
    app: Application,
    private val service: () -> SignInService,
    private val stored: () -> String?,
    private val presenter: (Context) -> Presenter<SignInView>,
    private val renew: () -> Unit,
    scope: CoroutineScope,
    private val before: (AccountsState.Known) -> Unit,
) : Accounts {
    constructor(app: Application, before: (AccountsState.Known) -> Unit) : this(
        app,
        { YouTubeServiceManager.instance().signInService },
        { GlobalPreferences.instance(app).mediaServiceAccountData },
        YTSignInPresenter::instance,
        { EngineSignIn.instance().checkAuth() },
        CoroutineScope(SupervisorJob() + Dispatchers.IO),
        before,
    )

    private val known = MutableStateFlow<AccountsState>(AccountsState.Reading)
    override val state: StateFlow<AccountsState> = known.asStateFlow()

    private val front = MutableStateFlow<Activity?>(null)
    private val prefs = app.getSharedPreferences("accounts", Context.MODE_PRIVATE)

    /** The account whose sign-in was put aside. */
    private var refused: String?
        get() = prefs.getString("refused", null)
        set(value) = prefs.edit { putString("refused", value) }

    /** The engine holds its listeners weakly: this keeps ours. */
    private val listener = SignInService.OnAccountChange { read() }

    init {
        app.registerActivityLifecycleCallbacks(FrontActivity(front))
        scope.launch {
            // The engine reads what it keeps on a thread of its own and does not say when it is done.
            withTimeoutOrNull(READ_TIMEOUT_MS) {
                while (service().accounts.isNullOrEmpty() && !stored().isNullOrEmpty()) delay(READ_STEP_MS)
            }
            service().addOnAccountChange(listener)
            read()
        }
    }

    @Synchronized
    private fun read() {
        val engine = service()
        val all = engine.accounts.orEmpty().mapNotNull { it?.toAccount() }.distinctBy(Account::id)
        val used = engine.selectedAccount?.toAccount()
        if (used != null && refused != null) refused = null
        val current = all.find { it.id == (used?.id ?: refused) }
        val now = AccountsState.Known(all, current, expired = current != null && used == null)
        before(now)
        known.value = now
    }

    override fun signIn(): Flow<SignInCode> = callbackFlow {
        val asking = presenter(front.filterNotNull().first())
        var shown = false
        var screen: SignInScreen? = null
        var renewal: Job? = null
        fun askAgain() {
            shown = false
            renewal = null
            asking.onViewInitialized()
        }
        launch {
            front.filterNotNull().collect { activity ->
                val first = screen == null
                screen = SignInScreen(
                    activity,
                    onCode = {
                        shown = true
                        trySend(it)
                        renewal?.cancel()
                        renewal = launch { delay(CODE_LASTS_MS); askAgain() }
                    },
                    onFailure = {
                        // The connection failed while the code waited for the phone: a new one goes on.
                        if (shown) {
                            shown = false
                            renewal?.cancel()
                            launch { askAgain() }
                        } else {
                            close(IllegalStateException("no code came"))
                        }
                    },
                    onDone = {
                        read()
                        close(IllegalStateException("no account came").takeIf { service().selectedAccount == null })
                    },
                )
                asking.setView(screen)
                if (first) asking.onViewInitialized()
            }
        }
        // It keeps the screen too, which the engine holds weakly.
        awaitClose { screen = null; asking.onViewDestroyed() }
    }.flowOn(Dispatchers.Main)

    // The engine holds its lock while it renews a sign-in over the network: neither may be asked for on the main thread.
    override suspend fun choose(account: Account) = change { engine -> engine.selectAccount(engine.find(account)) }

    override suspend fun remove(account: Account) = change { engine ->
        val removed = engine.find(account) ?: return@change
        val current = (state.value as? AccountsState.Known)?.current
        // First, so that nobody is ever signed out in between.
        if (current?.id == account.id) engine.accounts.firstOrNull { it !== removed && it?.toAccount() != null }?.let(engine::selectAccount)
        engine.removeAccount(removed)
    }

    private suspend fun change(what: (SignInService) -> Unit) = withContext(Dispatchers.IO) {
        what(service())
        read()
    }

    private fun SignInService.find(account: Account): EngineAccount? =
        accounts.orEmpty().find { it?.toAccount()?.id == account.id }

    internal val session = object : Session {
        override suspend fun known() {
            state.first { it is AccountsState.Known }
        }

        override suspend fun ready() {
            known()
            renew()
        }

        override suspend fun putAside(error: Throwable): Boolean {
            if (generateSequence(error, Throwable::cause).none { it.message.orEmpty().endsWith(REFUSED) }) return false
            change { engine ->
                val used = engine.selectedAccount ?: return@change
                refused = used.toAccount()?.id
                engine.selectAccount(null)
            }
            return true
        }

        override fun onAnswer() {
            val engine = service()
            check(engine.selectedAccount == null || "header=ok" in engine.printDebugInfo()) { "answered as to nobody" }
            read()
        }
    }

    private companion object {
        const val READ_TIMEOUT_MS = 2_000L
        const val READ_STEP_MS = 20L

        /** The engine gives a code up after ten minutes, and then writes it in the log: a new one is asked for before. */
        const val CODE_LASTS_MS = 590_000L

        /** What OAuth calls a sign-in that was taken back or has run out (RFC 6749, 5.2). */
        const val REFUSED = "invalid_grant"
    }
}

/**
 * The account, or null when the engine knows neither its name nor its address, as for a moment while it signs in, or has
 * no sign-in for it: once a start it adds back all that the service names, those removed here too.
 */
private fun EngineAccount.toAccount(): Account? {
    if (this is StoredAccount && refreshToken == null) return null
    val address = email?.trim()?.takeIf(String::isNotEmpty)
    val shown = name?.trim()?.takeIf(String::isNotEmpty) ?: address ?: return null
    // An address can have several accounts, one for each channel it runs, which the engine tells apart by a page's key.
    val page = (this as? StoredAccount)?.pageIdToken.orEmpty()
    return Account(
        id = hash("${address ?: shown}\n$page"),
        name = shown,
        address = address.takeIf { it != shown },
        pictureUrl = avatarImageUrl?.takeIf(String::isNotBlank),
    )
}

private fun hash(text: String): String =
    MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).take(8).joinToString("") { "%02x".format(it) }
