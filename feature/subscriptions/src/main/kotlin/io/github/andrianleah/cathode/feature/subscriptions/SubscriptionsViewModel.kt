package io.github.andrianleah.cathode.feature.subscriptions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.andrianleah.cathode.core.feed.ListsLoader
import io.github.andrianleah.cathode.core.model.Accounts
import io.github.andrianleah.cathode.core.model.AccountsState
import io.github.andrianleah.cathode.core.model.Connection
import io.github.andrianleah.cathode.core.model.Lists
import io.github.andrianleah.cathode.core.model.VideoList
import io.github.andrianleah.cathode.core.model.VideoRow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.onEach
import javax.inject.Inject
import kotlin.time.Duration

@HiltViewModel
internal class SubscriptionsViewModel @Inject constructor(
    source: Lists,
    accounts: Accounts,
    connection: Connection,
    private val visits: Visits,
) : ViewModel() {
    val account: StateFlow<AccountsState> = accounts.state

    private var before: Visit? = null

    /** Loads from its first use on: with nobody signed in there is nothing to ask for. */
    val lists by lazy {
        ListsLoader(
            source = source::channels,
            videos = { list ->
                // Before they show, so that they show with their heading.
                source.videos(list).run { if (list.kind == VideoList.Kind.All) onEach(::visit) else this }
            },
            outdated = source.outdated,
            connection = connection,
            scope = viewModelScope,
        )
    }

    private fun visit(rows: List<VideoRow>) {
        val current = (account.value as? AccountsState.Known)?.current ?: return
        before = rows.firstOrNull()?.let { visits.begin(current, it.videos) }
    }

    /** The videos of all channels in one row, or in two: [title] is said how long ago the last visit was. */
    fun sinceLastVisit(all: VideoRow, title: (Duration) -> String): List<VideoRow> = all.since(before) { title(visits.age(it)) }
}
