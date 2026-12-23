package io.github.andrianleah.cathode.feature.channel

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import io.github.andrianleah.cathode.core.designsystem.R as Icons
import io.github.andrianleah.cathode.core.feed.EmptyText
import io.github.andrianleah.cathode.core.feed.FeedPage
import io.github.andrianleah.cathode.core.model.Video

/** A playlist: its name, whose it is, and its videos in one row. The player goes on from the one that is opened. */
@Composable
internal fun PlaylistPage(model: PlaylistViewModel, onOpen: (Video) -> Unit) = FeedPage(
    model.feed,
    onOpen,
    above = remember(model) { playlistHeader(model.playlist) },
    empty = EmptyText(
        stringResource(R.string.channel_playlist_empty),
        stringResource(R.string.channel_playlist_empty_body),
        Icons.drawable.symbol_playlist_play,
    ),
)
