package io.github.andrianleah.cathode.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.andrianleah.cathode.core.feed.ListsLoader
import io.github.andrianleah.cathode.core.model.Accounts
import io.github.andrianleah.cathode.core.model.AccountsState
import io.github.andrianleah.cathode.core.model.Connection
import io.github.andrianleah.cathode.core.model.Lists
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

@HiltViewModel
internal class LibraryViewModel @Inject constructor(source: Lists, accounts: Accounts, connection: Connection) : ViewModel() {
    val account: StateFlow<AccountsState> = accounts.state

    /** Loads from its first use on: with nobody signed in there is nothing to ask for. */
    val lists by lazy { ListsLoader(source::library, source::videos, source.outdated, connection, viewModelScope) }
}
