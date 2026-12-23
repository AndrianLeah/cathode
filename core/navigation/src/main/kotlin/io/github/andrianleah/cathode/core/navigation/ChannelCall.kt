package io.github.andrianleah.cathode.core.navigation

import io.github.andrianleah.cathode.core.model.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate

/** A channel whose page was asked for from the player, which has no pages: the shell shows it as soon as it can. */
class ChannelCall {
    private val asked = MutableStateFlow<Channel?>(null)

    /** The one that was asked for and that nobody has shown yet. */
    val waiting: StateFlow<Channel?> = asked.asStateFlow()

    fun call(channel: Channel) {
        asked.value = channel
    }

    /** The one that waits; from now on none does. */
    fun take(): Channel? = asked.getAndUpdate { null }
}
