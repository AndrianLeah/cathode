package io.github.andrianleah.cathode.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.andrianleah.cathode.core.feed.FeedLoader
import io.github.andrianleah.cathode.core.model.Accounts
import io.github.andrianleah.cathode.core.model.AccountsState
import io.github.andrianleah.cathode.core.model.Connection
import io.github.andrianleah.cathode.core.model.Feeds
import io.github.andrianleah.cathode.core.model.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onEmpty
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
internal class HomeViewModel @Inject constructor(
    feeds: Feeds,
    accounts: Accounts,
    connection: Connection,
    settings: Settings,
) : ViewModel() {
    /** Whether the cards are the smaller ones of Compact home, as is known from the first frame on. */
    val compact: StateFlow<Boolean> = settings.compactHome

    /** Whether Home is what is live. */
    private val live = MutableStateFlow(false)

    // The service sometimes has nothing to suggest to who is not signed in: then Home is what is live.
    val feed = FeedLoader(
        source = {
            feeds.home().filter { it.isNotEmpty() }.onEach { live.value = false }
                .onEmpty { emitAll(feeds.live().onEach { live.value = true }) }
        },
        connection = connection,
        scope = viewModelScope,
    )

    /** What Home asks for over its rows, if anything. */
    val invitation: StateFlow<Invitation?> = combine(accounts.state, live) { account, live ->
        when {
            account !is AccountsState.Known -> null
            account.current == null -> Invitation.SignIn.takeIf { live }
            else -> Invitation.Again.takeIf { account.expired }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)
}
