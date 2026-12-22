package io.github.andrianleah.cathode.core.feed

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.cathode.core.designsystem.component.Loading
import io.github.andrianleah.cathode.core.designsystem.component.Message
import io.github.andrianleah.cathode.core.designsystem.component.MessageKind
import io.github.andrianleah.cathode.core.model.Video

/**
 * A page of videos from [feed]: its rows, or that they are on their way, or why there are none. It takes the focus when
 * it first shows, and what it then shows next takes it from what was there; focus that has gone elsewhere stays there.
 */
@Composable
fun FeedPage(
    feed: FeedLoader,
    onOpen: (Video) -> Unit,
    modifier: Modifier = Modifier,
    state: RowsState = rememberRowsState(),
) {
    LifecycleEventEffect(Lifecycle.Event.ON_START) { feed.onShown() }
    val shown by feed.state.collectAsStateWithLifecycle()
    val hasFocus = remember { mutableStateOf(true) }
    // Read as the page changes, while what had the focus is still there; later changes of the focus alone are not news.
    val takesFocus = remember(shown::class) { Snapshot.withoutReadObservation { hasFocus.value } }

    Box(modifier.fillMaxSize().onFocusChanged { hasFocus.value = it.hasFocus }) {
        when (val now = shown) {
            FeedState.Loading -> Waiting(takesFocus)
            FeedState.Offline -> FeedMessage(
                MessageKind.Offline, R.string.feed_offline_title, R.string.feed_offline_body, feed, takesFocus,
            )
            FeedState.Error -> FeedMessage(
                MessageKind.Error, R.string.feed_error_title, R.string.feed_error_body, feed, takesFocus,
            )
            is FeedState.Rows -> {
                VideoRows(now.rows, state, onOpen, feed::loadMore, takesFocus = takesFocus)
                // Other rows will come, unless it is only the page that goes away.
                DisposableEffect(state) { onDispose { if (feed.state.value !is FeedState.Rows) state.forget() } }
            }
        }
    }
}

/** The focus waits here too, unseen: a key pressed meanwhile must not get lost. */
@Composable
private fun Waiting(takesFocus: Boolean) {
    val requester = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (takesFocus) requester.requestFocus() }
    Loading(Modifier.focusRequester(requester).focusable().testTag("feed"))
}

@Composable
private fun FeedMessage(kind: MessageKind, title: Int, body: Int, feed: FeedLoader, takesFocus: Boolean) = Message(
    kind = kind,
    title = stringResource(title),
    body = stringResource(body),
    action = stringResource(R.string.feed_try_again),
    onAction = feed::reload,
    takesFocus = takesFocus,
)
