package io.github.andrianleah.cathode.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.andrianleah.cathode.core.feed.FeedLoader
import io.github.andrianleah.cathode.core.model.Connection
import io.github.andrianleah.cathode.core.model.Feeds
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.onEmpty
import javax.inject.Inject

@HiltViewModel
internal class HomeViewModel @Inject constructor(feeds: Feeds, connection: Connection) : ViewModel() {
    // The service sometimes has nothing to suggest to who is not signed in: then Home is what is live.
    val feed = FeedLoader(
        source = { feeds.home().filter { it.isNotEmpty() }.onEmpty { emitAll(feeds.live()) } },
        connection = connection,
        scope = viewModelScope,
    )
}
