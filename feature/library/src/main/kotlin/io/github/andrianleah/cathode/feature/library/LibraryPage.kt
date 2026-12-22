package io.github.andrianleah.cathode.feature.library

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.cathode.core.designsystem.component.RowPicture
import io.github.andrianleah.cathode.core.feed.EmptyText
import io.github.andrianleah.cathode.core.feed.ListLook
import io.github.andrianleah.cathode.core.feed.ListsPage
import io.github.andrianleah.cathode.core.feed.WithAccount
import io.github.andrianleah.cathode.core.model.Video
import io.github.andrianleah.cathode.core.model.VideoList
import io.github.andrianleah.cathode.core.model.VideoList.Kind
import io.github.andrianleah.cathode.core.designsystem.R as Icons

/** What you watched, saved and liked, then your playlists: a column of them, with the videos of one beside it. */
@Composable
internal fun LibraryPage(model: LibraryViewModel, onOpen: (Video) -> Unit, onSignIn: () -> Unit) {
    val account by model.account.collectAsStateWithLifecycle()
    WithAccount(
        account,
        title = stringResource(R.string.library_signed_out),
        body = stringResource(R.string.library_signed_out_body),
        icon = Icons.drawable.symbol_video_library,
        onSignIn = onSignIn,
    ) {
        ListsPage(model.lists, look = { it.look() }, onOpen = onOpen)
    }
}

/** How a list stands in the column: the service's own under Cathode's names, the playlists under theirs. */
@Composable
private fun VideoList.look(): ListLook = when (kind) {
    Kind.History -> look(
        stringResource(R.string.library_history), Icons.drawable.symbol_history, Icons.drawable.symbol_history,
        R.string.library_history_empty, R.string.library_history_empty_body,
    )
    Kind.WatchLater -> look(
        stringResource(R.string.library_later), Icons.drawable.symbol_schedule, Icons.drawable.symbol_schedule_filled,
        R.string.library_later_empty, R.string.library_later_empty_body,
    )
    Kind.Liked -> look(
        stringResource(R.string.library_liked), Icons.drawable.symbol_thumb_up, Icons.drawable.symbol_thumb_up_filled,
        R.string.library_liked_empty, R.string.library_liked_empty_body,
    )
    else -> look(
        title, Icons.drawable.symbol_playlist_play, Icons.drawable.symbol_playlist_play,
        R.string.library_playlist_empty, R.string.library_playlist_empty_body,
    )
}

@Composable
private fun look(
    name: String,
    @DrawableRes icon: Int,
    @DrawableRes filled: Int,
    @StringRes empty: Int,
    @StringRes emptyBody: Int,
) = ListLook(name, RowPicture.Symbol(icon, filled), EmptyText(stringResource(empty), stringResource(emptyBody), icon))
