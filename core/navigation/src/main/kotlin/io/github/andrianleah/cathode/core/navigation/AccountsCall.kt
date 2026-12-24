package io.github.andrianleah.cathode.core.navigation

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Accounts, asked for by a page that is not its own: the shell shows it as the rail does, or Sign in with nobody there. */
class AccountsCall {
    private val asked = MutableStateFlow(false)

    /** Whether somebody has asked and nobody has answered yet. */
    val waiting: StateFlow<Boolean> = asked.asStateFlow()

    fun call() {
        asked.value = true
    }

    /** Whether one waits; from now on none does. */
    fun take(): Boolean = asked.compareAndSet(expect = true, update = false)
}
