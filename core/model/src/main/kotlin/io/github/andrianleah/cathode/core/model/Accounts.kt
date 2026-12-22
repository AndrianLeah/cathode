package io.github.andrianleah.cathode.core.model

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** Someone signed in on this TV. [id] is the same at every start and does not say who it is. */
data class Account(val id: String, val name: String, val address: String?, val pictureUrl: String?)

sealed interface AccountsState {
    /** For a moment, as Cathode starts. */
    data object Reading : AccountsState

    /** [current] is null with nobody signed in; [expired] when the service no longer takes the sign-in of [current]. */
    data class Known(val all: List<Account>, val current: Account?, val expired: Boolean = false) : AccountsState
}

/** Who is signed in on this TV, and whose Home, channels and lists the pages show. */
interface Accounts {
    val state: StateFlow<AccountsState>

    /** The code to show, and a new one when it runs out. Ends when someone has signed in; fails when no code comes. */
    fun signIn(): Flow<SignInCode>

    /** Returns once the pages can ask for what is [account]'s. */
    suspend fun choose(account: Account)

    /** Deletes the sign-in of [account] from this TV; when it was the current one, the first of the others is next. */
    suspend fun remove(account: Account)
}

/** What a phone needs to sign in here: the [code] to enter at [address], or the [link] that brings it along. */
data class SignInCode(val code: String, val address: String, val link: String)
