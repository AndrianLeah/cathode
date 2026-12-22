package io.github.andrianleah.cathode.core.feed

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import io.github.andrianleah.cathode.core.model.Video

/**
 * A page of videos from [feed]: its rows, or that they are on their way, or why there are none. It takes the focus when
 * it first shows, and what it then shows next takes it from what was there; focus that has gone elsewhere stays there.
 * [above] stands over the first row, once there are rows.
 */
@Composable
fun FeedPage(
    feed: FeedLoader,
    onOpen: (Video) -> Unit,
    modifier: Modifier = Modifier,
    state: RowsState = rememberRowsState(),
    above: Above? = null,
) = FeedInTurn(
    feed, modifier,
    // The service always has something to show here.
    empty = { takesFocus -> CouldNotRead(offline = false, feed::reload, takesFocus) },
) { rows, takesFocus ->
    VideoRows(rows, state, onOpen, feed::loadMore, takesFocus = takesFocus, above = above)
    // Other rows will come, unless it is only the page that goes away.
    DisposableEffect(state) { onDispose { if (feed.state.value !is FeedState.Rows) state.forget() } }
}
