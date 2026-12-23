package io.github.andrianleah.cathode.core.navigation

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The remote's search key, from the shell, which hears it on any page, to the page that then listens. */
class SearchKey {
    private val waiting = MutableStateFlow(false)

    /** Whether it was pressed and nobody has done anything about it yet. */
    val pressed: StateFlow<Boolean> = waiting.asStateFlow()

    fun press() {
        waiting.value = true
    }

    /** Whether it was pressed; from now on it is as if it had not been. */
    fun take(): Boolean = waiting.compareAndSet(expect = true, update = false)
}
