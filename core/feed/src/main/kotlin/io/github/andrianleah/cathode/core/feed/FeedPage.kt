package io.github.andrianleah.cathode.core.feed

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.platform.testTag
import io.github.andrianleah.cathode.core.designsystem.component.CardSize
import io.github.andrianleah.cathode.core.designsystem.component.Message
import io.github.andrianleah.cathode.core.designsystem.component.MessageKind
import io.github.andrianleah.cathode.core.designsystem.component.isDown
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.model.Card

/**
 * A page of rows from [feed]: its rows, or that they are on their way, or why there are none. It takes the focus when
 * it first shows, and what it then shows next takes it from what was there; focus that has gone elsewhere stays there.
 * [above] stands over the first row. A page that may have nothing to show says so in the words of [empty]; without them,
 * that it has nothing is an error. While they are [resting] its rows are as [VideoRows] has them then; their cards are all
 * of one [size].
 */
@Composable
fun <T : Card> FeedPage(
    feed: FeedLoader<T>,
    onOpen: (T) -> Unit,
    modifier: Modifier = Modifier,
    state: RowsState = rememberRowsState(),
    above: Above? = null,
    empty: EmptyText? = null,
    resting: Boolean = false,
    size: CardSize = CardSize.Default,
) {
    if (above == null || !above.always) return Rows(feed, onOpen, modifier, Modifier, state, above, empty, resting, size)

    val under = remember { FocusRequester() }
    fun hasRows() = feed.state.value is FeedState.Rows
    Box(
        modifier
            .fillMaxSize()
            // Android itself would give the focus to what comes first, which is what stands above.
            .focusProperties {
                onEnter = {
                    if (resting) cancelFocusChange() else if (hasRows() || state.isAbove) state.requestFocus() else under.requestFocus()
                }
            }
            .focusGroup(),
    ) {
        Rows(
            feed, onOpen,
            Modifier.focusRequester(under).onKeyEvent { event ->
                (event.isDown(Key.DirectionUp) && above.takesFocus && !hasRows()).also { if (it) state.toAbove() }
            },
            room = Modifier.padding(top = Space.pageTop + above.height, bottom = Space.pageTop),
            state, above, empty, resting, size,
        )
        Header(above, state) {
            if (hasRows()) state.move(rowsDown = 1) else if (feed.state.value != FeedState.Empty) under.requestFocus()
        }
    }
}

/** The rows, or what there is in their place, which stands in the [room] there is for it. */
@Composable
private fun <T : Card> Rows(
    feed: FeedLoader<T>,
    onOpen: (T) -> Unit,
    modifier: Modifier,
    room: Modifier,
    state: RowsState,
    above: Above?,
    empty: EmptyText?,
    resting: Boolean,
    size: CardSize,
) = FeedInTurn(
    feed, modifier, room = room,
    empty = { takesFocus ->
        if (empty == null) CouldNotRead(offline = false, feed::reload, takesFocus)
        else Nothing(empty, takesFocus, toAbove = state::toAbove.takeIf { above != null && above.always && above.takesFocus })
    },
) { rows, takesFocus ->
    VideoRows(rows, state, onOpen, feed::loadMore, takesFocus = takesFocus, resting = resting, above = above, size = size)
    // Other rows will come, unless it is only the page that goes away.
    DisposableEffect(state) { onDispose { if (feed.state.value !is FeedState.Rows) state.forget() } }
}

/** Without a button the focus goes to what stands above, or waits here unseen, so that no key gets lost. */
@Composable
private fun Nothing(text: EmptyText, takesFocus: Boolean, toAbove: (() -> Unit)?) {
    if (text.action != null) return Message(
        MessageKind.Empty, text.title, text.body, text.action, text.onAction, takesFocus = takesFocus, icon = text.icon,
    )
    val requester = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (takesFocus) if (toAbove != null) toAbove() else requester.requestFocus() }
    Message(
        MessageKind.Empty, text.title, text.body, action = null, onAction = {},
        Modifier.focusRequester(requester).focusable().testTag("feed"), icon = text.icon,
    )
}
