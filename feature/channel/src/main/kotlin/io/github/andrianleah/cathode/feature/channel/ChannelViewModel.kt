package io.github.andrianleah.cathode.feature.channel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.andrianleah.cathode.core.feed.FeedLoader
import io.github.andrianleah.cathode.core.model.Channels
import io.github.andrianleah.cathode.core.model.Connection
import io.github.andrianleah.cathode.core.navigation.ChannelRoute
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
internal class ChannelViewModel @Inject constructor(
    saved: SavedStateHandle,
    private val channels: Channels,
    connection: Connection,
) : ViewModel() {
    val channel = saved.toRoute<ChannelRoute>().channel
    val feed = FeedLoader({ channels.rows(channel) }, connection, viewModelScope)

    /** Null with nobody signed in, and until it is known: there is nothing to press then. */
    val subscribed: StateFlow<Boolean?> = channels.subscribed(channel).stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Subscribes, or no longer. */
    fun toggle() {
        subscribed.value?.let { channels.setSubscribed(channel, !it) }
    }
}
