package io.github.andrianleah.cathode.core.feed

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import io.github.andrianleah.cathode.core.designsystem.component.RowTitle
import io.github.andrianleah.cathode.core.designsystem.component.VideoCard
import io.github.andrianleah.cathode.core.designsystem.component.cardHeight
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.model.Video
import io.github.andrianleah.cathode.core.model.VideoRow

/** A row asks for more videos when this many or fewer are left after the one you are on. */
private const val FEW_LEFT = 4

/**
 * Rows of videos, moved by the remote alone. The row you are on stands at the top of the page and its card in the first
 * or second place; [state] knows which. [onNearEnd] says that a row is about to run out of videos. The active card takes
 * the focus as the rows show, unless [takesFocus] is false, and whenever the focus comes into them.
 */
@Composable
fun VideoRows(
    rows: List<VideoRow>,
    state: RowsState,
    onOpen: (Video) -> Unit,
    onNearEnd: (row: Int) -> Unit,
    modifier: Modifier = Modifier,
    takesFocus: Boolean = true,
) {
    state.fit(rows, LocalDensity.current)
    LaunchedEffect(state) { if (takesFocus) state.requestFocus() }

    val currentNearEnd by rememberUpdatedState(onNearEnd)
    val row = state.activeRow
    val left = rows.getOrNull(row)?.run { videos.lastIndex - state.activeCard(row) }
    LaunchedEffect(row, left) { if (left != null && left <= FEW_LEFT) currentNearEnd(row) }

    val currentRows by rememberUpdatedState(rows)
    val currentOpen by rememberUpdatedState(onOpen)
    // While a held key runs ahead, the card with Android's focus is not yet the one that looks it: OK is for the latter.
    val open = remember(state) {
        {
            val active = currentRows.getOrNull(state.activeRow)?.videos?.getOrNull(state.activeCard(state.activeRow))
            if (active != null) currentOpen(active)
        }
    }
    CompositionLocalProvider(LocalBringIntoViewSpec provides NeverByFocus) {
        LazyColumn(
            state = state.list,
            modifier = modifier
                .fillMaxSize()
                .focusProperties { onEnter = { state.requestFocus() } }
                .focusGroup()
                .onKeyEvent { it.type == KeyEventType.KeyDown && state.press(it.key, currentNearEnd) },
            contentPadding = PaddingValues(top = Space.pageTop),
            userScrollEnabled = false,
        ) {
            items(rows.size) { index -> Row(rows[index], index, state, open) }
            // So that the last row, too, can stand at the top.
            item { Spacer(Modifier.fillParentMaxHeight()) }
        }
    }
}

/**
 * What a key does. Left on the first card does nothing here, so that the page around can open its rail; Right on the last
 * one asks for more, should those already asked for have failed to come.
 */
private fun RowsState.press(key: Key, onEnd: (row: Int) -> Unit): Boolean = when (key) {
    Key.DirectionLeft -> move(cardsRight = -1)
    Key.DirectionRight -> { if (!move(cardsRight = 1)) onEnd(activeRow); true }
    Key.DirectionUp -> { move(rowsDown = -1); true }
    Key.DirectionDown -> { move(rowsDown = 1); true }
    else -> false
}

@Composable
private fun Row(row: VideoRow, index: Int, state: RowsState, onOpen: () -> Unit) {
    val density = LocalDensity.current
    val own = state.row(index)
    val active by remember(state, index) { derivedStateOf { state.activeRow == index } }
    Column(Modifier.height(with(density) { own.height.toDp() })) {
        RowTitle(row.title, active, Modifier.padding(start = Space.pageStart, end = Space.playerSide))
        Spacer(Modifier.height(Space.rowTitle))
        // The row begins where the focused card's tone does: what has gone by is cut there, clear of the rail.
        LazyRow(
            state = own.list,
            modifier = Modifier
                .padding(start = Space.pageStart - Space.focusInset)
                .fillMaxWidth()
                .height(cardHeight(own.hasWave)),
            contentPadding = PaddingValues(start = Space.focusInset, end = rowEnd),
            horizontalArrangement = Arrangement.spacedBy(Space.cardGap),
            userScrollEnabled = false,
        ) {
            items(row.videos.size) { card -> Card(row.videos[card], index, card, state, onOpen) }
        }
    }
}

@Composable
private fun Card(video: Video, row: Int, card: Int, state: RowsState, onOpen: () -> Unit) {
    // Each card is drawn again only when what it shows of the focus changes, not at every step of its row.
    val focus by remember(state, row, card) { derivedStateOf { state.focusOf(row, card) } }
    val aside by remember(state, row, card) { derivedStateOf { state.asideOf(row, card) } }
    val requester = remember(state, row, card) { state.row(row).requester(card) }
    val awaited by remember(state, row, card) { derivedStateOf { state.focusOwed && state.isActive(row, card) } }
    if (awaited) LaunchedEffect(requester) { requester.requestFocus() }
    VideoCard(
        video = video,
        focus = { focus },
        onOpen = onOpen,
        modifier = Modifier
            .graphicsLayer { translationX = growth.toPx() * aside }
            .testTag("card $row $card")
            .focusRequester(requester)
            .onFocusChanged { if (it.isFocused) state.onFocused(row, card) }
            .focusProperties {
                // Only VideoRows moves the focus with the remote.
                left = FocusRequester.Cancel
                right = FocusRequester.Cancel
                up = FocusRequester.Cancel
                down = FocusRequester.Cancel
            },
    )
}

/** The focus never scrolls a list by itself: the lists would aim again at a card that is still moving. */
private object NeverByFocus : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = 0f
}
