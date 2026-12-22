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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.keepScreenOn
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.cathode.core.designsystem.component.ScrimPlace
import io.github.andrianleah.cathode.core.designsystem.component.VideoScrim
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.designsystem.token.Type
import io.github.andrianleah.cathode.core.model.Phase
import io.github.andrianleah.cathode.core.model.Player

/**
 * What [player] plays, and over it what the remote calls for. [video] fills the box it is given, which already has the
 * picture's proportions; that box is moved and scaled by a layer.
 */
@Composable
fun PlayerScreen(player: Player, onLeave: () -> Unit, video: @Composable (Modifier) -> Unit) {
    val scope = rememberCoroutineScope()
    val screen = remember(player) { PlayerScreenState(player, scope) }
    val state by player.state.collectAsStateWithLifecycle()
    val progress = player.progress.collectAsStateWithLifecycle()
    val aim = remember(screen) { { progress.value.run { copy(positionMs = screen.seek.targetMs ?: positionMs) } } }
    val showing = screen.showing
    BackHandler { if (!screen.onBack()) onLeave() }

    val places = remember { Places() }
    var lost by remember { mutableIntStateOf(0) }
    LaunchedEffect(showing, screen.offered != null, screen.notices.message == null, lost) {
        when {
            screen.notices.message != null -> Unit // Its button takes the focus.
            screen.offered != null -> places.skip.requestFocus()
            showing == Showing.Video || showing == Showing.Seeking -> places.screen.requestFocus()
            showing == Showing.Settings || showing == Showing.Captions -> places.pane.requestFocus()
            showing != Showing.Controls -> Unit
            screen.before == Showing.Settings -> places.settings.requestFocus()
            screen.before == Showing.Captions && state.captions.all.isNotEmpty() -> places.captions.requestFocus()
            else -> places.play.requestFocus()
        }
    }
    // Nobody touches the remote during a video: without this the TV would think nobody is there.
    val awake = state.phase == Phase.Playing || state.phase == Phase.Loading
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
            beside = showing.takeIf { it == Showing.Settings || it == Showing.Captions },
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
        ) { pane -> if (pane == Showing.Settings) SettingsPane(state, player, places.pane) else CaptionsPane(state, player, places.pane) }

        val titled = showing == Showing.Controls || showing == Showing.UpNext
        Fading(titled) { VideoScrim(ScrimPlace.Top) }
        Fading(showing == Showing.Controls, Modifier.align(Alignment.BottomStart)) { VideoScrim(ScrimPlace.Controls) }
        Fading(showing == Showing.Seeking, Modifier.align(Alignment.BottomStart)) { VideoScrim(ScrimPlace.Seeking) }
        Fading(showing == Showing.UpNext, Modifier.align(Alignment.BottomStart)) { VideoScrim(ScrimPlace.UpNext) }

        Fading(titled) {
            Title(
                state.video, Type.headlineLargeEmphasized, SysColor.onSurface,
                Modifier.padding(start = Space.playerSide, top = Space.pageTop, end = Space.playerSide),
            )
        }
        Fading(showing.takeIf { it == Showing.Controls || it == Showing.Seeking }, Modifier.fillMaxSize()) {
            Bar(state, aim, seeking = it == Showing.Seeking)
        }
        Fading(showing == Showing.Seeking, Modifier.fillMaxSize()) { Aim(player, state.chapters, aim) }
        Fading(showing == Showing.Controls, Modifier.fillMaxSize()) { Buttons(state, player, screen, places) }
        // Seeking and Up next need the room, and are there for a moment.
        Fading(showing == Showing.Video || showing == Showing.Controls, Modifier.fillMaxSize()) {
            val clear = when {
                showing == Showing.Controls -> UNDER_BAR + BAR_HEIGHT + Space.step6
                screen.offered != null -> OVER_SKIP + Space.step6
                else -> Space.playerSide
            }
            Caption(player, Type.caption, bottom = clear)
        }
        Fading(screen.offered, Modifier.fillMaxSize()) { SkipButton(it, screen::skip, places.skip) }
        val following = state.upNext?.takeIf { it.videos.isNotEmpty() && titled }
        Fading(following?.let { UpNext(it, open = showing == Showing.UpNext) }, Modifier.fillMaxSize()) { UpNextRow(it, screen::open) }
        NoticeMessage(screen.notices, onLeave)
    }
}
