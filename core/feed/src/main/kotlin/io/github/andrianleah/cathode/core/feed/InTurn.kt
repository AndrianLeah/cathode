package io.github.andrianleah.cathode.core.feed

import androidx.activity.compose.ReportDrawnWhen
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.cathode.core.designsystem.component.Loading
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.model.Card
import io.github.andrianleah.cathode.core.model.CardRow

/**
 * What shows one thing after the other, each of a class of its own. What it then shows next takes the focus from what was
 * there; focus that has gone elsewhere stays there. [hasFocus] says where it is, and first whether the first takes it.
 */
@Composable
internal fun <T : Any> InTurn(
    shown: T,
    modifier: Modifier = Modifier,
    hasFocus: MutableState<Boolean> = remember { mutableStateOf(true) },
    content: @Composable (shown: T, takesFocus: Boolean) -> Unit,
) {
    // Read as the page changes, while what had the focus is still there; later changes of the focus alone are not news.
    val takesFocus = remember(shown::class) { Snapshot.withoutReadObservation { hasFocus.value } }
    Box(modifier.fillMaxSize().onFocusChanged { hasFocus.value = it.hasFocus }) { content(shown, takesFocus) }
}

/**
 * What [feed] has to show: its [rows], or that they are on their way, or why there are none, in what begins at [start]. All
 * but the rows stands in the [room] there is for it. Once it is any of these but on its way, the page says that it shows
 * (`ReportDrawnWhen`): Android then knows that Cathode has started, and the opening over the first page leaves.
 */
@Composable
internal fun <T : Card> FeedInTurn(
    feed: FeedLoader<T>,
    modifier: Modifier = Modifier,
    hasFocus: MutableState<Boolean> = remember { mutableStateOf(true) },
    start: Dp = Space.pageStart,
    room: Modifier = Modifier,
    empty: @Composable (takesFocus: Boolean) -> Unit,
    rows: @Composable (rows: List<CardRow<T>>, takesFocus: Boolean) -> Unit,
) {
    LifecycleEventEffect(Lifecycle.Event.ON_START) { feed.onShown() }
    val shown by feed.state.collectAsStateWithLifecycle()
    ReportDrawnWhen { shown != FeedState.Loading }
    InTurn(shown, modifier, hasFocus) { now, takesFocus ->
        if (now is FeedState.Rows) rows(now.rows, takesFocus)
        else Box(room) {
            when (now) {
                FeedState.Offline -> CouldNotRead(offline = true, feed::reload, takesFocus, start)
                FeedState.Error -> CouldNotRead(offline = false, feed::reload, takesFocus, start)
                FeedState.Empty -> empty(takesFocus)
                else -> Waiting(takesFocus, start)
            }
        }
    }
}

/** The focus waits here too, unseen: a key pressed meanwhile must not get lost. */
@Composable
internal fun Waiting(takesFocus: Boolean, start: Dp = Space.pageStart) {
    val requester = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (takesFocus) requester.requestFocus() }
    Loading(Modifier.focusRequester(requester).focusable().testTag("feed"), start)
}
