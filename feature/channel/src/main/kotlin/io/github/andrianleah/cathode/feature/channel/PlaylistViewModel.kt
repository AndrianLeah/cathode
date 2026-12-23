package io.github.andrianleah.cathode.feature.channel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.andrianleah.cathode.core.feed.FeedLoader
import io.github.andrianleah.cathode.core.model.Connection
import io.github.andrianleah.cathode.core.model.Lists
import io.github.andrianleah.cathode.core.model.Playlist
import io.github.andrianleah.cathode.core.model.VideoList
import io.github.andrianleah.cathode.core.navigation.PlaylistRoute
import javax.inject.Inject

@HiltViewModel
internal class PlaylistViewModel(val playlist: Playlist, lists: Lists, connection: Connection) : ViewModel() {
    @Inject
    constructor(saved: SavedStateHandle, lists: Lists, connection: Connection) : this(saved.toRoute<PlaylistRoute>().playlist, lists, connection)

    val feed = FeedLoader({ lists.videos(VideoList(playlist.id, VideoList.Kind.Playlist, playlist.title)) }, connection, viewModelScope)
}
