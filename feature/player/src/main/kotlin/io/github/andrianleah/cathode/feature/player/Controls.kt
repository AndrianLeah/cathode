package io.github.andrianleah.cathode.feature.player

import android.text.BidiFormatter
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
import androidx.compose.ui.unit.Dp
import io.github.andrianleah.cathode.core.designsystem.component.AvatarButton
import io.github.andrianleah.cathode.core.designsystem.component.BarBetweenTimes
import io.github.andrianleah.cathode.core.designsystem.component.ExactText
import io.github.andrianleah.cathode.core.designsystem.component.IconButton
import io.github.andrianleah.cathode.core.designsystem.component.Mark
import io.github.andrianleah.cathode.core.designsystem.component.PlayButton
import io.github.andrianleah.cathode.core.designsystem.component.SeekBar
import io.github.andrianleah.cathode.core.designsystem.component.SeekTimes
import io.github.andrianleah.cathode.core.designsystem.component.TextButton
import io.github.andrianleah.cathode.core.designsystem.component.rememberBarInset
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

/** From the screen's bottom to the seek bar: over the controls, and while seeking, over the pill under its handle. */
internal val UNDER_BAR = UNDER_CONTROLS + Size.buttonPlay + Space.step3
internal val UNDER_SEEKING = Space.step12 + Space.step12 + Space.step1

/** Where the focus goes on the screen. */
internal class Places {
    val screen = FocusRequester()
    val skip = FocusRequester()
    val play = FocusRequester()

    /** What stands beside the video. */
    val pane = FocusRequester()
    private val openers = mutableMapOf<Showing, FocusRequester>()

    /** The button that opens [pane]; the comments and the chat have the same one. */
    fun of(pane: Showing): FocusRequester = openers.getOrPut(if (pane == Showing.Chat) Showing.Comments else pane, ::FocusRequester)
}

/** Whether this video has [pane] to open. */
internal fun PlayerState.offers(pane: Showing): Boolean = when (pane) {
    Showing.Settings -> true
    Showing.Captions -> captions.all.isNotEmpty()
    Showing.Comments, Showing.Chat -> about?.run { comments ?: chat } != null
    Showing.Description -> about != null
    Showing.Save -> yours != null
    Showing.Channel -> about?.channel != null
    else -> false
}

/** What plays, and who made it. */
@Composable
internal fun Title(video: Video?, style: TextStyle, detailsColor: Color, modifier: Modifier = Modifier) = Column(modifier) {
    ExactText(video?.title.orEmpty(), style, SysColor.onSurface, Modifier.testTag("video title"))
    Spacer(Modifier.height(Space.step1))
    // A name may be written from right to left, and would take the figures after it along.
    val channel = video?.channel?.let(BidiFormatter.getInstance()::unicodeWrap)
    val details = listOfNotNull(channel, video?.details).filter(String::isNotEmpty).joinToString(" · ")
    ExactText(details, Type.bodyMedium, detailsColor, Modifier.testTag("video details"))
}

/** Where the seek bar over the video begins and ends, from the screen's margins: its times stand there, on its line. */
@Composable
internal fun rememberBarInset(state: PlayerState, progress: () -> Progress): Dp =
    rememberBarInset({ progress().run { maxOf(durationMs, positionMs) } }, state.live)

/**
 * The seek bar between its times, over the controls or, while you seek, where they were: it goes from one to the other, and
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
    val at = if (over == Showing.Video) still else progress
    Timeline(
        state, at, seeking = over == Showing.Seeking,
        Modifier
            .align(Alignment.BottomStart)
            .padding(start = Space.playerSide, end = Space.playerSide, bottom = UNDER_BAR)
            .graphicsLayer { translationY = low.value * (UNDER_BAR - UNDER_SEEKING).toPx() },
        rememberBarInset(state, at),
    )
}

/**
 * The seek bar with its times under it or, with an [inset], beside it. Only what draws it reads [progress], which changes
 * twice a second and with every step you aim: nothing else hears of it.
 */
@Composable
internal fun Timeline(
    state: PlayerState,
    progress: () -> Progress,
    seeking: Boolean,
    modifier: Modifier = Modifier,
    inset: Dp? = null,
) {
    val at by rememberUpdatedState(progress)
    // The length of a live stream grows all the time, and is shown by nothing but the handle.
    val known by remember { derivedStateOf { at().durationMs } }
    val length = if (state.live && !seeking) 0L else known
    val edges = remember(state.chapters, length) { state.chapters.map { it.startMs.partOf(length) }.filterNot(Float::isNaN) }
    val parts = remember(state.segments) { state.segments.shown() }
    val marks = remember(parts, length) {
        if (length <= 0) emptyList() else parts.map { Mark(it.startMs.partOf(length), it.endMs.partOf(length), it.kind) }
    }
    val bar = @Composable {
        SeekBar(
            position = { at().run { if (state.live && !seeking && isNow) 1f else part } },
            loaded = { at().run { bufferedMs.partOf(durationMs) } },
            edges = edges,
            marks = marks,
            handle = seeking,
            modifier = Modifier.fillMaxWidth().testTag("bar"),
        )
    }
    if (inset == null) {
        Column(modifier, Arrangement.spacedBy(Space.step1)) {
            bar()
            SeekTimes({ at().positionMs }, length, state.live)
        }
        return
    }
    val part = if (seeking && parts.isNotEmpty()) {
        val here by remember(parts) { derivedStateOf { parts.at(at().positionMs) } }
        here?.let { stringResource(it.kind.partName) }
    } else null
    BarBetweenTimes(inset, { at().positionMs }, length, handle = seeking, state.live, modifier, part, bar)
}

/** Where the video is along its length, 0 to 1. */
internal val Progress.part: Float get() = positionMs.partOf(durationMs)

private val Progress.isNow: Boolean get() = durationMs - positionMs <= LIVE_EDGE_MS

/** How far along [whole] this is, 0 to 1; NaN when nobody knows its length. */
private fun Long.partOf(whole: Long): Float = if (whole > 0) toFloat() / whole else Float.NaN

/** Play and what goes with it in the middle; at the sides whose the video is, what you think of it, and what it can show beside it. */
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
    fun opener(pane: Showing, tag: String) = Modifier.testTag(tag).focusRequester(places.of(pane))
    Row(Modifier.align(Alignment.CenterStart), Arrangement.spacedBy(Space.step2), Alignment.CenterVertically) {
        val channel = state.about?.channel
        val name = channel?.title?.ifEmpty { null } ?: state.video?.channel.orEmpty()
        AvatarButton(
            name, channel?.pictureUrl, stringResource(R.string.player_channel, name), { screen.open(Showing.Channel) },
            opener(Showing.Channel, "channel button"), enabled = state.offers(Showing.Channel),
        )
        TextButton(
            stringResource(R.string.player_description), { screen.open(Showing.Description) },
            opener(Showing.Description, "description"), enabled = state.offers(Showing.Description),
        )
        if (yours != null) SubscribeButton(yours.subscribed, player, Modifier.testTag("subscribe"))
    }
    Row(Modifier.align(Alignment.Center), row, Alignment.CenterVertically) {
        IconButton(
            Look.drawable.symbol_skip_previous_filled, stringResource(R.string.player_previous), player::previous,
            Modifier.testTag("previous"),
        )
        val playing = state.phase != Phase.Paused
        PlayButton(
            playing, stringResource(if (playing) R.string.player_pause else R.string.player_play), screen::toggle,
            Modifier.testTag("play").focusRequester(places.play),
        )
        IconButton(
            Look.drawable.symbol_skip_next_filled, stringResource(R.string.player_next), player::next,
            Modifier.testTag("next"),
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
        val talk = if (state.about?.chat != null) Showing.Chat else Showing.Comments
        IconButton(
            if (talk == Showing.Chat) Look.drawable.symbol_forum else Look.drawable.symbol_comment,
            stringResource(if (talk == Showing.Chat) R.string.player_chat else R.string.player_comments), { screen.open(talk) },
            opener(talk, "comments"), enabled = state.offers(talk),
        )
        if (yours != null) {
            IconButton(
                if (state.saved) Look.drawable.symbol_bookmark_filled else Look.drawable.symbol_bookmark,
                stringResource(R.string.player_save), { screen.open(Showing.Save) }, opener(Showing.Save, "save"), on = state.saved,
            )
        }
        val captions = if (state.captions.chosen == null) Look.drawable.symbol_closed_caption else Look.drawable.symbol_closed_caption_filled
        IconButton(
            captions, stringResource(R.string.player_captions), { screen.open(Showing.Captions) },
            opener(Showing.Captions, "captions"), enabled = state.offers(Showing.Captions),
        )
        IconButton(
            Look.drawable.symbol_settings, stringResource(R.string.player_settings), { screen.open(Showing.Settings) },
            opener(Showing.Settings, "settings"),
        )
    }
}
