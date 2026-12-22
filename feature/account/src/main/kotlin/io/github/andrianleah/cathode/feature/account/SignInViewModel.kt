package io.github.andrianleah.cathode.feature.account

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.andrianleah.cathode.core.model.Accounts
import io.github.andrianleah.cathode.core.model.Connection
import io.github.andrianleah.cathode.core.model.SignInCode
import io.github.andrianleah.cathode.core.model.cameBack
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import javax.inject.Inject

/** How far the sign-in has come. */
internal sealed interface SignInState {
    /** The code is on its way. */
    data object Asking : SignInState

    /** [code] waits for the phone. */
    data class Code(val code: SignInCode) : SignInState
    data object Offline : SignInState
    data object Failed : SignInState

    /** Someone has signed in; the page still has its [last] code as it goes away. */
    data class Done(val last: SignInCode?) : SignInState
}

/** Asks for a code to sign in with, for as long as the page is there. */
@HiltViewModel
internal class SignInViewModel @Inject constructor(
    private val accounts: Accounts,
    private val connection: Connection,
) : ViewModel() {
    private val shown = MutableStateFlow<SignInState>(SignInState.Asking)
    val state: StateFlow<SignInState> = shown.asStateFlow()

    private var asking: Job? = null

    init {
        ask()
    }

    /** Asks for a new code, in place of what is there. */
    fun ask() {
        asking?.cancel()
        asking = viewModelScope.launch {
            do {
                shown.value = SignInState.Asking
                if (signedIn()) return@launch
            } while (connection.cameBack(gone = { shown.value = SignInState.Offline }))
            shown.value = SignInState.Failed
        }
    }

    /** Shows each code as it comes, until someone has signed in; false when there is none to show. */
    private suspend fun signedIn(): Boolean {
        var last: SignInCode? = null
        var failed = false
        accounts.signIn()
            .catch {
                failed = true
                // Its kind only: the text of what the service answers can have the code in it.
                Log.w(TAG, "There is no code to sign in with: ${it.javaClass.simpleName}")
            }
            .collect {
                last = it
                shown.value = SignInState.Code(it)
            }
        if (!failed) shown.value = SignInState.Done(last)
        return !failed
    }

    private companion object {
        const val TAG = "CathodeAccount"
    }
}
