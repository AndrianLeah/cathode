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
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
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
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import io.github.andrianleah.cathode.core.designsystem.component.RowTitle
import io.github.andrianleah.cathode.core.designsystem.component.VideoCard
import io.github.andrianleah.cathode.core.designsystem.component.cardHeight
import io.github.andrianleah.cathode.core.designsystem.component.cardWidth
import io.github.andrianleah.cathode.core.designsystem.component.isRepeated
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.model.Video
import io.github.andrianleah.cathode.core.model.VideoRow

/** A row asks for more videos when this many or fewer are left after the one you are on. */
private const val FEW_LEFT = 4

/*
 * What the lists make ready past the screen's edges while nothing moves, and keep there: a screen of rows below and less
 * above, and two cards on each side. A row takes longer to make than a frame lasts: made as it comes on screen, it would
 * hold the page still.
 */
private val ROWS_READY = LazyLayoutCacheWindow(aheadFraction = 1f, behindFraction = 0.66f, isNonScrollCachingEnabled = true)
private val CARDS_READY = ((cardWidth + Space.cardGap) * 2).let { LazyLayoutCacheWindow(it, it, isNonScrollCachingEnabled = true) }

/**
 * Rows of videos, moved by the remote alone. The row you are on stands at the top of the page and its card in the first
 * or second place; [state] knows which. [onNearEnd] says that a row is about to run out of videos. The active card takes
 * the focus as the rows show, unless [takesFocus] is false, and whenever the focus comes into them.
 *
 * The first card stands [start] from the screen's side and the first title [top] from its top. While the rows are
 * [resting] none of them shows the focus and nothing takes it; when they wake, the active card grows and takes it.
 */
@Composable
fun VideoRows(
    rows: List<VideoRow>,
    state: RowsState,
    onOpen: (Video) -> Unit,
    onNearEnd: (row: Int) -> Unit,
    modifier: Modifier = Modifier,
    takesFocus: Boolean = true,
    start: Dp = Space.pageStart,
    top: Dp = Space.pageTop,
    resting: Boolean = false,
) {
    state.fit(rows, LocalDensity.current, start, resting)
    LaunchedEffect(state, resting) {
        state.wake(!resting)
        if (takesFocus) state.requestFocus()
    }

    val currentNearEnd by rememberUpdatedState(onNearEnd)
    val row = state.activeRow
    val left = rows.getOrNull(row)?.run { videos.lastIndex - state.activeCard(row) }
    LaunchedEffect(row, left, resting) { if (!resting && left != null && left <= FEW_LEFT) currentNearEnd(row) }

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
                .onFocusChanged { state.hasFocus = it.hasFocus }
                .focusProperties { onEnter = { if (resting) cancelFocusChange() else state.requestFocus() } }
                .focusGroup()
                .onKeyEvent { it.type == KeyEventType.KeyDown && state.press(it, currentNearEnd) },
            contentPadding = PaddingValues(top = top),
            userScrollEnabled = false,
            cacheWindow = ROWS_READY,
        ) {
            items(rows.size) { index -> Row(rows[index], index, state, start, resting, open) }
            // So that the last row, too, can stand at the top.
            item { Spacer(Modifier.fillParentMaxHeight()) }
        }
    }
}

/**
 * What a key does. Left on the first card and Up on the first row do nothing here: they are for the page around, whose
 * rail opens. Right on the last card asks for more, should those already asked for have failed to come: once, however long
 * it is held.
 */
private fun RowsState.press(event: KeyEvent, onEnd: (row: Int) -> Unit): Boolean = when (event.key) {
    Key.DirectionLeft -> move(cardsRight = -1)
    Key.DirectionRight -> { if (!move(cardsRight = 1) && !event.isRepeated) onEnd(activeRow); true }
    Key.DirectionUp -> move(rowsDown = -1)
    Key.DirectionDown -> { move(rowsDown = 1); true }
    else -> false
}

@Composable
private fun Row(row: VideoRow, index: Int, state: RowsState, start: Dp, resting: Boolean, onOpen: () -> Unit) {
    val density = LocalDensity.current
    val own = state.row(index)
    val active by remember(state, index) { derivedStateOf { state.activeRow == index } }
    Column(Modifier.height(with(density) { own.height.toDp() })) {
        RowTitle(row.title, active && !resting, Modifier.padding(start = start, end = Space.playerSide))
        Spacer(Modifier.height(Space.rowTitle))
        // The row begins where the focused card's tone does: what has gone by is cut there, clear of the rail.
        LazyRow(
            state = own.list,
            modifier = Modifier
                .padding(start = start - Space.focusInset)
                .fillMaxWidth()
                .height(cardHeight(own.hasWave)),
            contentPadding = PaddingValues(start = Space.focusInset, end = rowEnd),
            horizontalArrangement = Arrangement.spacedBy(Space.cardGap),
            userScrollEnabled = false,
            cacheWindow = CARDS_READY,
        ) {
            items(row.videos.size) { card -> Card(row.videos[card], index, card, state, onOpen) }
        }
    }
}

@Composable
private fun Card(video: Video, row: Int, card: Int, state: RowsState, onOpen: () -> Unit) {
    val requester = remember(state, row, card) { state.row(row).requester(card) }
    val awaited by remember(state, row, card) { derivedStateOf { state.focusOwed && state.isActive(row, card) } }
    if (awaited) LaunchedEffect(requester) { requester.requestFocus() }
    VideoCard(
        video = video,
        focus = { state.focusOf(row, card) },
        onOpen = onOpen,
        modifier = Modifier
            .graphicsLayer { translationX = growth.toPx() * state.asideOf(row, card) }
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
