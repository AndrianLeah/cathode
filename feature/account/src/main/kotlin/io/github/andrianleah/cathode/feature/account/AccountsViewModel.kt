package io.github.andrianleah.cathode.feature.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.andrianleah.cathode.core.model.Account
import io.github.andrianleah.cathode.core.model.Accounts
import io.github.andrianleah.cathode.core.model.AccountsState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Switches between the accounts and removes them, one thing at a time. */
@HiltViewModel
internal class AccountsViewModel @Inject constructor(private val accounts: Accounts) : ViewModel() {
    val state: StateFlow<AccountsState> = accounts.state

    private val waiting = MutableStateFlow<Account?>(null)

    /** The account that is on its way in or out: until it is there, nothing else is done. */
    val busy: StateFlow<Account?> = waiting.asStateFlow()

    fun choose(account: Account) = alone(account) { accounts.choose(account) }

    fun remove(account: Account) = alone(account) { accounts.remove(account) }

    private fun alone(account: Account, what: suspend () -> Unit) {
        if (!waiting.compareAndSet(null, account)) return
        viewModelScope.launch {
            try {
                what()
            } finally {
                waiting.value = null
            }
        }
    }
}
