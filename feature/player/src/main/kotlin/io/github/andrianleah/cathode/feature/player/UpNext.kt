package io.github.andrianleah.cathode.feature.player

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.andrianleah.cathode.core.designsystem.component.CardSize
import io.github.andrianleah.cathode.core.designsystem.component.LocalCardSize
import io.github.andrianleah.cathode.core.designsystem.component.ScrimPlace
import io.github.andrianleah.cathode.core.designsystem.component.VideoScrim
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.Springs
import io.github.andrianleah.cathode.core.feed.VideoRows
import io.github.andrianleah.cathode.core.feed.cardsTop
import io.github.andrianleah.cathode.core.feed.longer
import io.github.andrianleah.cathode.core.feed.rememberRowsState
import io.github.andrianleah.cathode.core.model.Video
import io.github.andrianleah.cathode.core.model.VideoRow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * From the screen's bottom to the cards' tops: their words end at the margin there, and their tone reaches past it. As in
 * every row, the videos it starts with decide whether there is room for a wave: it does not move while you are on it.
 */
private fun CardSize.top(row: VideoRow) = height(row.hasWave) - Space.focusInsetBottom + Space.step12

private val VideoRow.hasWave: Boolean get() = cards.any { it.watched != null }

/** The black behind the open [row], up to its heading, which stands higher when there is room for a wave. */
@Composable
internal fun UpNextScrim(row: VideoRow) {
    val size = LocalCardSize.current
    val place = if (size == CardSize.Compact) ScrimPlace.UpNextCompact else ScrimPlace.UpNext
    VideoScrim(place, Modifier.testTag("up next scrim"), more = size.wave(row.hasWave))
}

/** The videos that follow: open, with only their tops under the controls, or [over] the video alone, only ready. */
internal data class UpNext(val row: VideoRow, val over: Showing) {
    val open: Boolean get() = over == Showing.UpNext
}

/**
 * The same cards show their tops and stand in full: a layer moves them, and nothing is composed on the way. Once they are
 * gone with the controls they start again from the first.
 */
@Composable
internal fun BoxScope.UpNextRow(upNext: UpNext, onOpen: (Video) -> Unit) = key(upNext.row.cards.first().id) {
    val scope = rememberCoroutineScope()
    val following = remember(upNext.row) { Following(upNext.row, scope) }
    val size = LocalCardSize.current
    val cards = remember(upNext.row, size) { size.top(upNext.row) }
    val title = stringResource(R.string.player_up_next)
    val rows = remember(following.row, title) { listOf(following.row.copy(title = title)) }
    val state = rememberRowsState()
    LaunchedEffect(upNext.over) { if (upNext.over == Showing.Video) state.toStart() }
    val up by animateFloatAsState(if (upNext.open) 1f else 0f, Springs.defaultSpatial(), label = "up next")
    VideoRows(
        rows, state, onOpen, onNearEnd = { following.more() },
        Modifier
            .align(Alignment.BottomStart)
            .height(Space.pageTop + cardsTop + cards)
            .graphicsLayer { translationY = (1f - up) * (cards - Size.peek).toPx() }
            .onKeyEvent { it.key == Key.DirectionLeft }, // On the first card there is nowhere to go.
        start = Space.playerSide, resting = !upNext.open, size = size,
    )
}

/** The row as the player gave it, and longer by what was asked for since: while it is open the player leaves it alone. */
@Stable
private class Following(row: VideoRow, private val scope: CoroutineScope) {
    var row by mutableStateOf(row)
        private set
    private var asked: Job? = null

    fun more() {
        if (asked?.isActive == true) return
        asked = scope.launch { row = row.longer() }
    }
}
