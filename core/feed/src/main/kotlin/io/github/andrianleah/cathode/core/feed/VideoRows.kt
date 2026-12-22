package io.github.andrianleah.cathode.core.feed

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import io.github.andrianleah.cathode.core.designsystem.component.RowTitle
import io.github.andrianleah.cathode.core.designsystem.component.VideoCard
import io.github.andrianleah.cathode.core.designsystem.component.CardSize
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.model.Video
import io.github.andrianleah.cathode.core.model.VideoRow

/** A row asks for more videos when this many or fewer are left after the one you are on. */
private const val FEW_LEFT = 4

/**
 * What a page has over its first row, and goes away with it: [height] tall, with what it leaves free under itself. In
 * [content] one thing takes the focus, with the modifier it is given: Up goes there from the first row, and Down back.
 */
@Immutable
class Above(val height: Dp, val content: @Composable (focus: Modifier) -> Unit)

/**
 * Rows of videos, moved by the remote alone. The row you are on stands at the top of the page and its card in the first
 * or second place; [state] knows which. [onNearEnd] says that a row is about to run out of videos. The active card takes
 * the focus as the rows show, unless [takesFocus] is false, and whenever the focus comes into them.
 *
 * The first card stands [start] from the screen's side. While the rows are [resting] none of them shows the focus and
 * nothing takes it, and their titles are not there; when they wake, the active card grows and takes it.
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
    resting: Boolean = false,
    above: Above? = null,
) {
    state.fit(rows, LocalDensity.current, start, resting, above?.height ?: Dp.Hairline)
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
                .onKeyEvent { event ->
                    // Right on the last card asks for more, should those already asked for have failed to come.
                    event.moves(state::move) { key -> if (key == Key.DirectionRight && !state.isAbove) currentNearEnd(state.activeRow) }
                },
            contentPadding = PaddingValues(top = Space.pageTop),
            userScrollEnabled = false,
            cacheWindow = ROWS_READY,
        ) {
            items(rows.size) { index -> Row(rows[index], index, state, start, open, above.takeIf { index == 0 }) }
            // So that the last row, too, can stand at the top.
            item { Spacer(Modifier.fillParentMaxHeight()) }
        }
    }
}

@Composable
private fun Row(row: VideoRow, index: Int, state: RowsState, start: Dp, onOpen: () -> Unit, above: Above?) {
    val density = LocalDensity.current
    val own = state.row(index)
    val active by remember(state, index) { derivedStateOf { state.activeRow == index } }
    Column(Modifier.height(with(density) { state.height(index).toDp() })) {
        if (above != null) {
            Box(Modifier.height(above.height)) {
                above.content(Modifier.focusOnce(state.focusOwed && state.isAbove, state.aboveRequester, state::onAboveFocused))
            }
        }
        RowTitle(
            row.title, active,
            Modifier.graphicsLayer { alpha = state.titles().coerceIn(0f, 1f) }.padding(start = start, end = Space.playerSide),
        )
        Spacer(Modifier.height(Space.rowTitle))
        StripRow(own, row.videos.size, CardSize.Default.height(own.hasWave)) { card -> Card(row.videos[card], index, card, state, onOpen) }
    }
}

@Composable
private fun Card(video: Video, row: Int, card: Int, state: RowsState, onOpen: () -> Unit) {
    val requester = remember(state, row, card) { state.row(row).requester(card) }
    val awaited by remember(state, row, card) { derivedStateOf { state.focusOwed && state.isActive(row, card) } }
    VideoCard(
        video = video,
        focus = { state.focusOf(row, card) },
        onOpen = onOpen,
        modifier = Modifier
            .graphicsLayer { translationX = growth.toPx() * state.asideOf(row, card) }
            .testTag("card $row $card")
            .cardFocus(requester, awaited) { state.onFocused(row, card) },
    )
}
