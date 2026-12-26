package io.github.andrianleah.cathode.feature.player

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.keepScreenOn
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import io.github.andrianleah.cathode.core.designsystem.component.Fading
import io.github.andrianleah.cathode.core.designsystem.component.ScrimPlace
import io.github.andrianleah.cathode.core.designsystem.component.VideoScrim
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.designsystem.token.Type
import io.github.andrianleah.cathode.core.model.Channel
import io.github.andrianleah.cathode.core.model.Connection
import io.github.andrianleah.cathode.core.model.Phase
import io.github.andrianleah.cathode.core.model.Player
import io.github.andrianleah.cathode.core.model.SegmentKind
import kotlinx.coroutines.delay

/** From a video's first picture until what may come over it is made: what said that it was waited for is gone by then. */
private const val AHEAD_MS = 1_000L

/**
 * What [player] plays, and over it what the remote calls for. [video] fills the box it is given, which already has the
 * picture's proportions; that box is moved and scaled by a layer. [onChannel] leaves the video for a channel's page.
 * [skips] is asked at each moment for the kinds of marked part that are skipped by themselves.
 */
@Composable
fun PlayerScreen(
    player: Player,
    connection: Connection,
    onLeave: () -> Unit,
    onChannel: (Channel) -> Unit,
    skips: () -> Set<SegmentKind>,
    video: @Composable (Modifier) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val kinds by rememberUpdatedState(skips)
    val screen = remember(player) { PlayerScreenState(player, connection, scope, skips = { kinds() }) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(screen, lifecycle) { lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { screen.notices.follow() } }
    val state by player.state.collectAsStateWithLifecycle()
    val progress = player.progress.collectAsStateWithLifecycle()
    val aim = remember(screen) { { progress.value.run { copy(positionMs = screen.seek.targetMs ?: positionMs) } } }
    val showing = screen.showing
    val comments = rememberComments(state.about?.comments)
    BackHandler {
        // Asked now, not by what was last drawn: Back may come right after the OK that opened the replies.
        val wentBack = screen.showing == Showing.Comments && comments?.back() == true || screen.onBack()
        if (!wentBack) onLeave()
    }

    // Made only when called for, the controls would hold their first frame for a tenth of a second on the Shield.
    val ready by produceState(false, state.hasPicture) {
        value = false
        if (!state.hasPicture) return@produceState
        delay(AHEAD_MS)
        value = true
    }

    val places = remember { Places() }
    var lost by remember { mutableIntStateOf(0) }
    LaunchedEffect(showing, screen.offered != null, screen.notices.message == null, lost) {
        when {
            screen.notices.message != null -> Unit // Its button takes the focus.
            screen.offered != null -> places.skip.requestFocus()
            showing == Showing.Video || showing == Showing.Seeking -> places.screen.requestFocus()
            showing.isBeside -> places.pane.requestFocus()
            showing != Showing.Controls -> Unit
            state.offers(screen.before) -> places.of(screen.before).requestFocus()
            else -> places.play.requestFocus()
        }
    }
    // Nobody touches the remote during a video: without this the TV would think nobody is there.
    val awake = state.phase == Phase.Playing || state.phase == Phase.Loading && screen.notices.message == null
    Box(
        Modifier
            .fillMaxSize()
            .then(if (awake) Modifier.keepScreenOn() else Modifier)
            .onPreviewKeyEvent(screen::onKey)
            .onFocusChanged { if (!it.hasFocus) lost++ }
            .focusGroup(),
    ) {
        // The screen's own focus. It stands beside what else can have it, not around: Compose would spend Back on coming
        // out to it, and nothing here would hear of it.
        Spacer(Modifier.matchParentSize().focusRequester(places.screen).focusable())
        Stage(
            beside = showing.takeIf { it.isBeside },
            state.aspect,
            video = {
                video(it)
                if (!state.hasPicture) Spacer(it.background(SysColor.surface))
            },
            over = { Waiting(screen.notices) },
            caption = { Caption(player, Type.bodyLargeEmphasized, bottom = Space.step8) },
            under = {
                Column(verticalArrangement = Arrangement.spacedBy(Space.step6)) {
                    Title(state.video, Type.headlineSmallEmphasized, SysColor.onSurfaceVariant)
                    Timeline(state, aim, seeking = false)
                }
            },
        ) { Beside(it, state, comments, player, screen, places.pane, onChannel) }

        val titled = showing == Showing.Controls || showing == Showing.UpNext
        Fading(titled, ahead = ready) { VideoScrim(ScrimPlace.Top) }
        Fading(showing == Showing.Controls, Modifier.align(Alignment.BottomStart), ready) { VideoScrim(ScrimPlace.Controls) }
        Fading(showing == Showing.Seeking, Modifier.align(Alignment.BottomStart)) { VideoScrim(ScrimPlace.Seeking) }
        Fading(showing == Showing.UpNext, Modifier.align(Alignment.BottomStart)) {
            state.upNext?.let { UpNextScrim(it) }
        }

        Fading(titled, ahead = ready) {
            Title(
                state.video, Type.headlineSmallEmphasized, SysColor.onSurface,
                Modifier.padding(start = Space.playerSide, top = Space.pageTop, end = Space.playerSide),
            )
        }
        // What is ready for the bar and for Up next is how they are over the video alone, which is out of sight.
        val alone = Showing.Video.takeIf { ready }
        // Under the buttons: over them it would hide them from a service that reads the screen, for all it reaches up there.
        val following = state.upNext?.takeIf { it.cards.isNotEmpty() }
        Fading(
            following?.takeIf { titled }?.let { UpNext(it, showing) }, Modifier.fillMaxSize(),
            ahead = alone?.let { following?.let { row -> UpNext(row, it) } },
        ) { UpNextRow(it, screen::open) }
        Fading(showing.takeIf { it == Showing.Controls || it == Showing.Seeking }, Modifier.fillMaxSize(), ahead = alone) {
            Bar(state, aim, it)
        }
        Fading(showing == Showing.Seeking, Modifier.fillMaxSize()) { Aim(player, state, aim) }
        Fading(showing == Showing.Controls, Modifier.fillMaxSize(), ready) { Buttons(state, player, screen, places) }
        // Seeking and Up next need the room, and are there for a moment.
        Fading(showing == Showing.Video || showing == Showing.Controls, Modifier.fillMaxSize()) {
            val clear = when {
                showing == Showing.Controls -> UNDER_BAR + Size.seekHandleHeight + Space.step6
                screen.offered != null || screen.skipped != null -> OVER_SKIP + Space.step6
                else -> Space.playerSide
            }
            Caption(player, Type.caption, bottom = clear)
        }
        Fading(screen.offered, Modifier.fillMaxSize()) { SkipButton(it, screen::skip, places.skip) }
        Fading(
            screen.skipped, Modifier.fillMaxSize(),
            ahead = if (ready) state.segments.firstOrNull { it.kind in skips() } else null,
        ) { SkippedNote(it) }
        NoticeMessage(screen.notices, onLeave)
    }
}
