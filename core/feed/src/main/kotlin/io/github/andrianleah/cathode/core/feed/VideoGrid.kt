package io.github.andrianleah.cathode.core.feed

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Constraints
import io.github.andrianleah.cathode.core.designsystem.component.CardSize
import io.github.andrianleah.cathode.core.designsystem.component.RowTitle
import io.github.andrianleah.cathode.core.designsystem.component.FeedCard
import io.github.andrianleah.cathode.core.designsystem.component.WordsAhead
import io.github.andrianleah.cathode.core.designsystem.component.isRepeated
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.model.Video
import io.github.andrianleah.cathode.core.model.VideoRow

/** The grid asks for more videos when this many lines or fewer are left after the one you are on. */
private const val FEW_LINES_LEFT = 2

/** As many lines as show at once, the one you are on first. */
private const val LINES_ON_SCREEN = 3

/**
 * Videos three to a line, moved by the remote alone. The line you are on stands at the top, and its other two give the
 * one you are on the width it needs. Every one of [sections] starts a line, under its title if it has one; [onNearEnd]
 * says that the last of them is about to run out. The grid keeps free at its start whatever [modifier] says; the active
 * card takes the focus as the grid shows, if it [takesFocus], and whenever the focus comes into it.
 */
@Composable
fun VideoGrid(
    sections: List<VideoRow>,
    state: GridState,
    onOpen: (Video) -> Unit,
    onNearEnd: () -> Unit,
    modifier: Modifier = Modifier,
    takesFocus: Boolean = true,
) {
    val density = LocalDensity.current
    state.fit(sections, density, takesFocus)
    LaunchedEffect(state) { if (takesFocus) state.requestFocus() }

    val currentNearEnd by rememberUpdatedState(onNearEnd)
    val currentOpen by rememberUpdatedState(onOpen)
    val lines = state.lines
    val nearEnd by remember(state) { derivedStateOf { state.lines.lastIndex - state.activeLine <= FEW_LINES_LEFT } }
    LaunchedEffect(nearEnd, lines.lastOrNull()?.run { first + videos.size }) { if (nearEnd) currentNearEnd() }
    val turns = rememberTurns(first = state.activeLine, atOnce = 1, onScreen = LINES_ON_SCREEN)
    // While a held key runs ahead, the card with Android's focus is not yet the one that looks it: OK is for the latter.
    val open = remember(state) { { state.video?.let { currentOpen(it) } ?: Unit } }

    WordsAhead(remember(sections) { sections.flatMap { it.cards } }, CardSize.Compact)
    CompositionLocalProvider(LocalBringIntoViewSpec provides NeverByFocus) {
        LazyColumn(
            state = state.list,
            modifier = modifier
                .fillMaxSize()
                .readAloudAtRest(state.key) { state.moves }
                .onFocusChanged { state.onFocus(it.hasFocus) }
                .focusProperties { onEnter = { state.requestFocus() } }
                .focusGroup()
                .onKeyEvent { event ->
                    state.key.hear(event)
                    // Down on the last line asks for more, should those already asked for have failed to come.
                    event.moves({ down, right -> state.key.pace.tooSoon(event) || state.move(down, right, event.isRepeated) }) { key ->
                        if (key == Key.DirectionDown) currentNearEnd()
                    }
                },
            contentPadding = PaddingValues(top = Space.pageTop),
            userScrollEnabled = false,
            cacheWindow = ROWS_READY,
        ) {
            items(lines.size) { index ->
                turns.Item(index, room = Modifier.height(with(density) { state.height(index).toDp() })) {
                    Line(lines[index], index, state, open)
                }
            }
            // So that the last line, too, can stand at the top.
            item { Spacer(Modifier.fillParentMaxHeight()) }
        }
    }
}

/** A line: its title, and its cards where they stand at rest, as large as they get. What moves, moves in its layers. */
@Composable
private fun Line(line: GridLine, index: Int, state: GridState, onOpen: () -> Unit) {
    val look = state.lineLook(index)
    val active by remember(state, index) { derivedStateOf { state.attentive && state.activeLine == index } }
    val narrow by remember(state, index) { derivedStateOf { active && !state.key.runs } }
    Layout(
        content = {
            line.videos.forEachIndexed { column, video -> Card(video, line.first + column, "card $index $column", narrow, state, onOpen) }
            if (line.title != null) RowTitle(line.title, active)
        },
        modifier = Modifier.graphicsLayer { translationY = look.lower },
    ) { parts, constraints ->
        val lead = state.lead(index)
        val placed = parts.map { it.measure(Constraints(maxWidth = constraints.maxWidth)) }
        layout(constraints.maxWidth, state.height(index)) {
            placed.forEachIndexed { at, part ->
                if (at < line.videos.size) part.place(at * columnStep(), lead)
                else part.place(0, lead - Space.rowTitle.roundToPx() - part.height)
            }
        }
    }
}

@Composable
private fun Card(video: Video, index: Int, tag: String, narrowWords: Boolean, state: GridState, onOpen: () -> Unit) {
    val requester = remember(state, index) { state.requester(index) }
    // A held key takes Android's focus along only where it stops: on its way it is worth nothing, and moving it is slow.
    val awaited by remember(state, index) { derivedStateOf { state.focusOwed && !state.key.runs && state.active == index } }
    val look = state.cardLook(index)
    FeedCard(
        card = video,
        focus = { look.focus },
        onOpen = onOpen,
        modifier = Modifier
            .graphicsLayer { translationX = look.aside }
            .testTag(tag)
            .cardFocus(requester, awaited) { state.onFocused(index) },
        size = CardSize.Compact,
        squeeze = { look.squeeze },
        narrowWords = narrowWords,
        passedBy = remember(state) { { state.key.runs } },
    )
}
