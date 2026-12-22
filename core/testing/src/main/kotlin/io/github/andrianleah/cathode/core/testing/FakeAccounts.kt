package io.github.andrianleah.cathode.core.testing

import io.github.andrianleah.cathode.core.model.Account
import io.github.andrianleah.cathode.core.model.Accounts
import io.github.andrianleah.cathode.core.model.AccountsState
import io.github.andrianleah.cathode.core.model.SignInCode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update

/** Accounts that a test signs in; with [slow], [choose] and [remove] wait for [answer]. */
class FakeAccounts(
    vararg all: Account,
    current: Account? = all.firstOrNull(),
    private val slow: Boolean = false,
) : Accounts {
    override val state = MutableStateFlow<AccountsState>(AccountsState.Known(all.toList(), current))

    /** How many times a page has asked to sign in, and how many of those are still waiting. */
    var asked = 0
        private set
    var waiting = 0
        private set
    var chosen = 0
        private set

    private var codes = Channel<SignInCode>(Channel.UNLIMITED)
    private var answered = CompletableDeferred<Unit>()

    override fun signIn(): Flow<SignInCode> = flow {
        asked++
        waiting++
        codes = Channel(Channel.UNLIMITED)
        try {
            codes.receiveAsFlow().collect { emit(it) }
        } finally {
            waiting--
        }
    }

    /** The service sends a code. */
    fun give(code: SignInCode) = codes.trySend(code)

    /** The service sends none, or no longer takes the one it sent: its answer says which. */
    fun fail() = codes.close(IllegalStateException(NO_CODE))

    /** The phone has signed [account] in. */
    fun finish(account: Account) {
        change { AccountsState.Known(it.all.filter { one -> one.id != account.id } + account, account) }
        codes.close()
    }

    fun answer() {
        answered.complete(Unit)
        answered = CompletableDeferred()
    }

    override suspend fun choose(account: Account) {
        chosen++
        if (slow) answered.await()
        change { it.copy(current = account, expired = false) }
    }

    override suspend fun remove(account: Account) {
        if (slow) answered.await()
        change { before ->
            val left = before.all - account
            before.copy(all = left, current = if (before.current == account) left.firstOrNull() else before.current)
        }
    }

    private fun change(what: (AccountsState.Known) -> AccountsState) = state.update { what(it as AccountsState.Known) }

    companion object {
        const val NO_CODE = "KVQ-TMB-RWX was refused"
    }
}
