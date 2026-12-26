package io.github.andrianleah.cathode.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.andrianleah.cathode.core.designsystem.component.Fading
import io.github.andrianleah.cathode.core.designsystem.component.Loading
import io.github.andrianleah.cathode.core.designsystem.component.Message
import io.github.andrianleah.cathode.core.designsystem.component.MessageKind
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.model.Connection
import io.github.andrianleah.cathode.core.model.Phase
import io.github.andrianleah.cathode.core.model.Player
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import io.github.andrianleah.cathode.core.feed.R as Feed

/** A wait shorter than this is not worth a word. */
private const val PATIENCE_MS = 500L

/** Nor a failure shorter than this: the engine mends many by itself. */
private const val MENDING_MS = 1_000L

/** Android also calls offline a network that it could not check, where that is blocked: there most videos play before this. */
private const val OFFLINE_MS = 10_000L

/** After 20 seconds in which nothing came the engine tries again: by now its second try has had as long, or it has stopped. */
private const val GIVING_UP_MS = 40_000L

/** What stands in place of a video that does not play; [reason] is the service's, or empty. */
@Immutable
internal data class Notice(val kind: MessageKind, val reason: String = "")

/**
 * What the screen says of a video that does not play yet, or cannot: the engine goes on trying, or stops, and what it
 * would say of it does not show. While something is read beside the video ([reading]), only the service's own word on
 * it comes. [onMessage] runs as a [message] does.
 */
@Stable
internal class Notices(
    private val player: Player,
    private val connection: Connection,
    private val reading: () -> Boolean,
    private val onMessage: () -> Unit,
) {
    /** Whether the video has kept you waiting. */
    var waiting by mutableStateOf(false)
        private set

    /** Why nothing plays, or null. */
    var message by mutableStateOf<Notice?>(null)
        private set

    /** For as long as the screen is seen: out of sight nothing loads, and nobody waits. */
    suspend fun follow(): Unit = coroutineScope {
        launch {
            player.state.map { it.phase == Phase.Loading }.distinctUntilChanged().collectLatest { loading ->
                if (loading) delay(PATIENCE_MS)
                waiting = loading
            }
        }
        launch {
            var of: String? = null
            val now = player.state.map { it.video?.id to it.phase }.distinctUntilChanged()
            combine(now, connection.online, ::Pair).collectLatest { (now, online) ->
                val (id, phase) = now
                suspend fun say(kind: MessageKind, reason: String = "", after: Long = if (message == null || id != of) MENDING_MS else 0) {
                    delay(after)
                    of = id
                    message = Notice(kind, reason)
                    onMessage()
                }
                when (phase) {
                    is Phase.Failed -> say(MessageKind.Error, phase.reason)
                    is Phase.Upcoming -> say(MessageKind.Upcoming, phase.reason)
                    Phase.Loading -> {
                        // The engine asks again for a video that has not begun: what was said stands until it knows more.
                        if (id != null && id != of || online && message?.kind == MessageKind.Offline) message = null
                        delay(if (online) GIVING_UP_MS else OFFLINE_MS)
                        if (online) player.tryAgain()
                        snapshotFlow(reading).first { !it }
                        say(if (online) MessageKind.Error else MessageKind.Offline, after = 0)
                    }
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
internal fun NoticeMessage(notices: Notices, onLeave: () -> Unit) = Fading(notices.message) { (kind, reason) ->
    val (title, body) = when (kind) {
        MessageKind.Offline -> Feed.string.feed_offline_title to Feed.string.feed_offline_body
        MessageKind.Upcoming -> R.string.player_upcoming_title to R.string.player_upcoming_body
        else -> R.string.player_failed_title to R.string.player_failed_body
    }
    Box(Modifier.fillMaxSize().background(SysColor.surface)) {
        Message(
            kind = kind,
            title = stringResource(title),
            body = reason.ifEmpty { stringResource(body) },
            action = stringResource(R.string.player_go_back),
            onAction = onLeave,
            start = Space.playerSide,
        )
    }
}
