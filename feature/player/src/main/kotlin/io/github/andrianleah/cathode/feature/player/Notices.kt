package io.github.andrianleah.cathode.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.andrianleah.cathode.core.designsystem.component.Fading
import io.github.andrianleah.cathode.core.designsystem.component.Loading
import io.github.andrianleah.cathode.core.designsystem.component.Message
import io.github.andrianleah.cathode.core.designsystem.component.MessageKind
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.model.Phase
import io.github.andrianleah.cathode.core.model.Player
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** A wait shorter than this is not worth a word. */
private const val PATIENCE_MS = 500L

/** Nor a failure shorter than this: the engine mends many by itself. */
private const val MENDING_MS = 1_000L

/** What the screen says of a video that does not play yet, or cannot. [onMessage] runs as a [message] comes. */
@Stable
internal class Notices(player: Player, scope: CoroutineScope, onMessage: () -> Unit) {
    /** Whether the video has kept you waiting. */
    var waiting by mutableStateOf(false)
        private set

    /** Why nothing plays: [Phase.Failed], [Phase.Upcoming], or null. */
    var message by mutableStateOf<Phase?>(null)
        private set

    init {
        scope.launch {
            player.state.map { it.phase == Phase.Loading }.distinctUntilChanged().collectLatest { loading ->
                if (loading) delay(PATIENCE_MS)
                waiting = loading
            }
        }
        scope.launch {
            var of: String? = null
            player.state.map { it.video?.id to it.phase }.distinctUntilChanged().collectLatest { (id, phase) ->
                when (phase) {
                    is Phase.Failed, is Phase.Upcoming -> {
                        if (message == null || id != of) delay(MENDING_MS)
                        of = id
                        message = phase
                        onMessage()
                    }
                    // The engine asks again for a video that has not begun: what was said stands until it knows more.
                    Phase.Loading -> if (id != null && id != of) message = null
                    Phase.Playing, Phase.Paused -> message = null
                }
            }
        }
    }
}

/** Over the video and under the controls, which work all the same. */
@Composable
internal fun Waiting(notices: Notices) =
    Fading(notices.waiting && notices.message == null) { Loading(start = Space.playerSide) }

/** In place of the video. */
@Composable
internal fun NoticeMessage(notices: Notices, onLeave: () -> Unit) = Fading(notices.message) { phase ->
    val failed = phase is Phase.Failed
    val reason = if (phase is Phase.Failed) phase.reason else (phase as? Phase.Upcoming)?.reason.orEmpty()
    Box(Modifier.fillMaxSize().background(SysColor.surface)) {
        Message(
            kind = if (failed) MessageKind.Error else MessageKind.Upcoming,
            title = stringResource(if (failed) R.string.player_failed_title else R.string.player_upcoming_title),
            body = reason.ifEmpty { stringResource(if (failed) R.string.player_failed_body else R.string.player_upcoming_body) },
            action = stringResource(R.string.player_go_back),
            onAction = onLeave,
            start = Space.playerSide,
        )
    }
}
