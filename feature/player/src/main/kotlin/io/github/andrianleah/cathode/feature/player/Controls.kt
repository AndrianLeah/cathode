package io.github.andrianleah.cathode.feature.player

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import io.github.andrianleah.cathode.core.designsystem.component.ActionButton
import io.github.andrianleah.cathode.core.designsystem.component.ExactText
import io.github.andrianleah.cathode.core.designsystem.component.IconButton
import io.github.andrianleah.cathode.core.designsystem.component.IconButtonSize
import io.github.andrianleah.cathode.core.designsystem.component.Mark
import io.github.andrianleah.cathode.core.designsystem.component.PlayButton
import io.github.andrianleah.cathode.core.designsystem.component.SeekBar
import io.github.andrianleah.cathode.core.designsystem.component.SeekTimes
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.Springs
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.designsystem.token.Type
import io.github.andrianleah.cathode.core.model.Opinion
import io.github.andrianleah.cathode.core.model.Phase
import io.github.andrianleah.cathode.core.model.Player
import io.github.andrianleah.cathode.core.model.PlayerState
import io.github.andrianleah.cathode.core.model.Progress
import io.github.andrianleah.cathode.core.model.Video
import io.github.andrianleah.cathode.core.designsystem.R as Look

/** How near the end of a live stream counts as now: it is always some seconds behind. */
private const val LIVE_EDGE_MS = 30_000L

/** From the screen's bottom to the controls: Up next's cards show under them. */
private val UNDER_CONTROLS = Size.peek + Space.step6

/** From the screen's bottom to the seek bar's times, under the controls' and while seeking. */
internal val UNDER_BAR = UNDER_CONTROLS + Size.buttonPlay
internal val UNDER_SEEKING = Space.step12

/** The seek bar with its times under it. */
internal val BAR_HEIGHT = Size.seekHandleHeight + Space.step1 + Space.step12

/** Where the focus goes on the screen. */
internal class Places {
    val screen = FocusRequester()
    val skip = FocusRequester()
    val play = FocusRequester()
    val captions = FocusRequester()
    val settings = FocusRequester()

    /** What stands beside the video. */
    val pane = FocusRequester()
}

/** What plays, and who made it. */
@Composable
internal fun Title(video: Video?, style: TextStyle, detailsColor: Color, modifier: Modifier = Modifier) = Column(modifier) {
    ExactText(video?.title.orEmpty(), style, SysColor.onSurface, Modifier.testTag("video title"))
    Spacer(Modifier.height(Space.step1))
    val details = listOfNotNull(video?.channel, video?.details).filter(String::isNotEmpty).joinToString(" · ")
    ExactText(details, Type.bodyMedium, detailsColor, Modifier.testTag("video details"))
}

/**
 * The seek bar with its times, over the controls or, while you seek, where they were: it goes from one to the other, and
 * comes [over] the video alone, where it is only ready, in its place. There it does not follow the video either.
 */
@Composable
internal fun BoxScope.Bar(state: PlayerState, progress: () -> Progress, over: Showing) {
    val low = remember { Animatable(if (over == Showing.Seeking) 1f else 0f) }
    var shown by remember { mutableStateOf(over != Showing.Video) }
    LaunchedEffect(over) {
        val place = if (over == Showing.Seeking) 1f else 0f
        val moves = shown
        shown = over != Showing.Video
        if (moves) low.animateTo(place, Springs.defaultSpatial()) else low.snapTo(place)
    }
    val still = remember(progress) { { Snapshot.withoutReadObservation(progress) } }
    Timeline(
        state, if (over == Showing.Video) still else progress, seeking = over == Showing.Seeking,
        Modifier
            .align(Alignment.BottomStart)
            .padding(start = Space.playerSide, end = Space.playerSide, bottom = UNDER_BAR)
            .graphicsLayer { translationY = low.value * (UNDER_BAR - UNDER_SEEKING).toPx() },
    )
}

/**
 * The seek bar with its times. Only what draws it reads [progress], which changes twice a second and with every step you
 * aim: nothing else hears of it.
 */
@Composable
internal fun Timeline(state: PlayerState, progress: () -> Progress, seeking: Boolean, modifier: Modifier = Modifier) {
    val at by rememberUpdatedState(progress)
    // The length of a live stream grows all the time, and is shown by nothing but the handle.
    val known by remember { derivedStateOf { at().durationMs } }
    val length = if (state.live && !seeking) 0L else known
    val edges = remember(state.chapters, length) { state.chapters.map { it.startMs.partOf(length) }.filterNot(Float::isNaN) }
    val marks = remember(state.segments, length) {
        if (length <= 0) emptyList() else state.segments.map { Mark(it.startMs.partOf(length), it.endMs.partOf(length), it.kind) }
    }
    Column(modifier, Arrangement.spacedBy(Space.step1)) {
        SeekBar(
            position = { at().run { if (state.live && !seeking && isNow) 1f else part } },
            loaded = { at().run { bufferedMs.partOf(durationMs) } },
            edges = edges,
            marks = marks,
            handle = seeking,
            modifier = Modifier.fillMaxWidth().testTag("bar"),
        )
        val part = if (seeking && state.segments.isNotEmpty()) {
            val here by remember(state.segments) { derivedStateOf { state.segments.at(at().positionMs) } }
            here?.let { stringResource(it.kind.partName) }
        } else null
        SeekTimes({ at().positionMs }, length, handle = seeking, live = state.live, part = part)
    }
}

/** Where the video is along its length, 0 to 1. */
internal val Progress.part: Float get() = positionMs.partOf(durationMs)

private val Progress.isNow: Boolean get() = durationMs - positionMs <= LIVE_EDGE_MS

/** How far along [whole] this is, 0 to 1; NaN when nobody knows its length. */
private fun Long.partOf(whole: Long): Float = if (whole > 0) toFloat() / whole else Float.NaN

/** Play and what goes with it in the middle; what you think of the video, and what it has to choose from, at the sides. */
@Composable
internal fun BoxScope.Buttons(state: PlayerState, player: Player, screen: PlayerScreenState, places: Places) = Box(
    Modifier
        .align(Alignment.BottomStart)
        .padding(start = Space.playerSide, end = Space.playerSide, bottom = UNDER_CONTROLS)
        .fillMaxWidth()
        .height(Size.buttonPlay),
) {
    val row = Arrangement.spacedBy(Space.step6)
    val yours = state.yours
    if (yours != null) {
        ActionButton(
            stringResource(if (yours.subscribed) R.string.player_subscribed else R.string.player_subscribe),
            { player.setSubscribed(!yours.subscribed) },
            Modifier.testTag("subscribe").align(Alignment.CenterStart), chosen = yours.subscribed,
        )
    }
    Row(Modifier.align(Alignment.Center), row, Alignment.CenterVertically) {
        IconButton(
            Look.drawable.symbol_skip_previous_filled, stringResource(R.string.player_previous), player::previous,
            Modifier.testTag("previous"), IconButtonSize.Medium,
        )
        val playing = state.phase != Phase.Paused
        PlayButton(
            playing, stringResource(if (playing) R.string.player_pause else R.string.player_play), screen::toggle,
            Modifier.testTag("play").focusRequester(places.play),
        )
        IconButton(
            Look.drawable.symbol_skip_next_filled, stringResource(R.string.player_next), player::next,
            Modifier.testTag("next"), IconButtonSize.Medium,
        )
    }
    Row(Modifier.align(Alignment.CenterEnd), row) {
        if (yours != null) {
            val liked = yours.opinion == Opinion.Liked
            IconButton(
                if (liked) Look.drawable.symbol_thumb_up_filled else Look.drawable.symbol_thumb_up,
                stringResource(if (liked) R.string.player_like_back else R.string.player_like),
                { player.setOpinion(if (liked) Opinion.None else Opinion.Liked) }, Modifier.testTag("like"), on = liked,
            )
            val disliked = yours.opinion == Opinion.Disliked
            IconButton(
                if (disliked) Look.drawable.symbol_thumb_down_filled else Look.drawable.symbol_thumb_down,
                stringResource(if (disliked) R.string.player_dislike_back else R.string.player_dislike),
                { player.setOpinion(if (disliked) Opinion.None else Opinion.Disliked) }, Modifier.testTag("dislike"), on = disliked,
            )
        }
        val captions = if (state.captions.chosen == null) Look.drawable.symbol_closed_caption else Look.drawable.symbol_closed_caption_filled
        IconButton(
            captions, stringResource(R.string.player_captions), screen::openCaptions,
            Modifier.testTag("captions").focusRequester(places.captions), enabled = state.captions.all.isNotEmpty(),
        )
        IconButton(
            Look.drawable.symbol_settings, stringResource(R.string.player_settings), screen::openSettings,
            Modifier.testTag("settings").focusRequester(places.settings),
        )
    }
}
