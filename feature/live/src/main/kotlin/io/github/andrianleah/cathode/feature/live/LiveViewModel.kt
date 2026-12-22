package io.github.andrianleah.cathode.feature.live

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.andrianleah.cathode.core.feed.FeedLoader
import io.github.andrianleah.cathode.core.model.Connection
import io.github.andrianleah.cathode.core.model.Feeds
import javax.inject.Inject

@HiltViewModel
internal class LiveViewModel @Inject constructor(feeds: Feeds, connection: Connection) : ViewModel() {
    val feed = FeedLoader(feeds::live, connection, viewModelScope)
}
