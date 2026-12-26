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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import io.github.andrianleah.cathode.core.designsystem.component.CardSize
import io.github.andrianleah.cathode.core.designsystem.component.FeedCard
import io.github.andrianleah.cathode.core.designsystem.component.LocalCardSize
import io.github.andrianleah.cathode.core.designsystem.component.RowTitle
import io.github.andrianleah.cathode.core.designsystem.component.WordsAhead
import io.github.andrianleah.cathode.core.designsystem.component.faded
import io.github.andrianleah.cathode.core.designsystem.component.isRepeated
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.model.Card
import io.github.andrianleah.cathode.core.model.CardRow
import kotlinx.coroutines.flow.first

/** As many rows show at once, the last in part. */
private const val ROWS_ON_SCREEN = 2

/** As many cards of a row show at once, the last in part. A row asks for more once no more are left after the one you are on. */
private val CardSize.onScreen: Int get() = if (this == CardSize.Compact) 5 else 4

/** Whether the rows have shown before: nothing is drawn by it. */
private class Shows {
    var already = false
}

/**
 * Rows of videos, channels and playlists, moved by the remote alone. The row you are on stands at the top of the page and its card in the first
 * or second place; [state] knows which. [onNearEnd] says that the row you stop on is about to run out of cards. The
 * active card takes the focus as the rows show, unless [takesFocus] is false, and whenever the focus comes into them.
 *
 * The first card stands [start] from the screen's side. While the rows are [resting] none of them shows the focus and
 * nothing takes it, and their titles are not there; when they wake, the active card grows and takes it. All the cards are
 * of one [size].
 */
@Composable
fun <T : Card> VideoRows(
    rows: List<CardRow<T>>,
    state: RowsState,
    onOpen: (T) -> Unit,
    onNearEnd: (row: Int) -> Unit,
    modifier: Modifier = Modifier,
    takesFocus: Boolean = true,
    start: Dp = Space.pageStart,
    resting: Boolean = false,
    above: Above? = null,
    size: CardSize = LocalCardSize.current,
) {
    state.fit(rows, LocalDensity.current, size, start, resting, above)
    val shows = remember(state) { Shows() }
    LaunchedEffect(state, resting) {
        state.wake(!resting)
        // Rows that wake are where you go; those that come first may find the focus elsewhere.
        if (takesFocus || shows.already) state.requestFocus()
        shows.already = true
    }

    val currentRows by rememberUpdatedState(rows)
    val currentNearEnd by rememberUpdatedState(onNearEnd)
    val row = state.activeRow
    LaunchedEffect(state, row, resting, size) {
        if (resting) return@LaunchedEffect
        // The rows a held key runs past need no more cards: each would be a request, ten a second. The last of them may
        // hear that the key is up before the page has gone on to the next. Along a row it asks on its way, or the row
        // would end under it.
        snapshotFlow { row == state.activeRow && !state.key.runs }.first { it }
        snapshotFlow { currentRows.getOrNull(row)?.run { cards.lastIndex - state.activeCard(row) } }
            .collect { left -> if (left != null && left <= size.onScreen) currentNearEnd(row) }
    }

    val currentOpen by rememberUpdatedState(onOpen)
    // While a held key runs ahead, the card with Android's focus is not yet the one that looks it: OK is for the latter.
    val open = remember(state) {
        {
            val active = currentRows.getOrNull(state.activeRow)?.cards?.getOrNull(state.activeCard(state.activeRow))
            if (active != null) currentOpen(active)
        }
    }
    WordsAhead(remember(rows) { rows.flatMap { it.cards } }, size)
    CompositionLocalProvider(LocalBringIntoViewSpec provides NeverByFocus) {
        LazyColumn(
            state = state.list,
            modifier = modifier
                .fillMaxSize()
                .readAloudAtRest(state.key) { state.moves }
                .onFocusChanged { state.hasFocus = it.hasFocus }
                .focusProperties { onEnter = { if (resting) cancelFocusChange() else state.requestFocus() } }
                .focusGroup()
                .onKeyEvent { event ->
                    state.key.hear(event)
                    // A step down brings a whole row; one to the right a single card, which can keep up with the key.
                    fun move(down: Int, right: Int) = down != 0 && state.key.pace.tooSoon(event) || state.move(down, right, held = event.isRepeated)
                    // Right on the last card asks for more, should those already asked for have failed to come.
                    event.moves(::move) { key -> if (key == Key.DirectionRight && !state.isAbove) currentNearEnd(state.activeRow) }
                },
            contentPadding = PaddingValues(top = Space.pageTop),
            userScrollEnabled = false,
            cacheWindow = ROWS_READY,
        ) {
            items(rows.size) { index ->
                val own = state.row(index)
                // Rows made again, as for cards of another size, are others: theirs too come one by one, and take the focus.
                key(own) { Row(rows[index], own, index, state, start, open, above.takeIf { index == 0 }) }
            }
            // So that the last row, too, can stand at the top.
            item { Spacer(Modifier.fillParentMaxHeight()) }
        }
    }
}

/**
 * A row, which a step of the focus does not make again, nor a key held down or let go: with it Compose would make every
 * card in it again. What changes with these is read further in, by the title, by the list, or as the row is laid out.
 */
@Composable
private fun Row(row: CardRow<*>, own: RowState, index: Int, state: RowsState, start: Dp, onOpen: () -> Unit, above: Above?) {
    val density = LocalDensity.current
    // A row that a held key runs past needs no card beyond the screen's edge: they come once the key is up, for one row
    // with each frame, from the one you stop on.
    val ready = produceState(Snapshot.withoutReadObservation { !state.key.runs }, state) {
        if (value) return@produceState
        snapshotFlow { state.key.runs }.first { !it }
        val below = index - state.activeRow
        repeat(if (below < 0) -2 * below else 2 * below + 1) { withFrameNanos {} }
        value = true
    }
    val turns = rememberTurns(first = Snapshot.withoutReadObservation { own.active }, atOnce = 1, onScreen = own.size.onScreen, state.oneByOne)
    val shows = remember(state, index) { derivedStateOf { index - state.activeRow in 0 until ROWS_ON_SCREEN } }
    Column(Modifier.height(with(density) { state.height(index).toDp() }).then(turns).readAloud { shows.value }) {
        if (above != null) {
            Box(Modifier.height(above.height)) { if (!above.always) above.content(Modifier.aboveFocus(state)) }
        }
        if (own.hasTitle) {
            Title(row.title, index, state, Modifier.faded(state::titles).padding(start = start, end = Space.playerSide))
            Spacer(Modifier.height(Space.rowTitle))
        }
        val height = own.size.height(own.hasWave)
        StripRow(own, row.cards.size, height, ready = { ready.value }) { card ->
            turns.Item(card, room = Modifier.size(own.sizes.card, height)) {
                CardInRow(row.cards[card], own, index, card, state, onOpen)
            }
        }
    }
}

@Composable
private fun Title(text: String, row: Int, state: RowsState, modifier: Modifier) {
    val active by remember(state, row) { derivedStateOf { state.activeRow == row && !state.isAbove } }
    RowTitle(text, active, modifier)
}

@Composable
private fun CardInRow(shown: Card, own: RowState, row: Int, card: Int, state: RowsState, onOpen: () -> Unit) {
    val requester = remember(own, card) { own.requester(card) }
    val look = remember(own, card) { state.look(row, card) }
    // A held key takes Android's focus along only where it stops, as in a grid.
    val awaited by remember(state, row, card) { derivedStateOf { state.focusOwed && !state.key.runs && state.isActive(row, card) } }
    FeedCard(
        card = shown,
        focus = { look.focus },
        onOpen = onOpen,
        modifier = Modifier
            .graphicsLayer { translationX = look.aside }
            .testTag("card $row $card")
            .cardFocus(requester, awaited) { state.onFocused(row, card) },
        size = own.size,
        squeeze = { look.squeeze },
        // Always: words that waited for the focus to come to their row would be laid out anew at each step up or down, those
        // of two rows in one frame.
        narrowWords = own.sizes.narrows,
        passedBy = remember(state) { { state.key.runs } },
    )
}
