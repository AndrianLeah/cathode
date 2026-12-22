package io.github.andrianleah.cathode.feature.player

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.andrianleah.cathode.core.model.Player
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.math.pow

private const val STEP_MS = 10_000L

/** How much longer a step gets with every second the key is held. */
private const val FASTER = 1.5

/** The video jumps once you have stopped for this long: each jump has to load. */
private const val STOPPED_MS = 600L

/**
 * Where you aim in the video before it jumps there. [onSent] runs when it has jumped by itself, [onDropped] when the
 * video changed and there is nowhere left to go: what was aimed at in one is never sent to the next.
 */
@Stable
internal class SeekState(
    private val player: Player,
    private val scope: CoroutineScope,
    private val onSent: () -> Unit,
    private val onDropped: () -> Unit,
) {
    /** Null while you do not aim. */
    var targetMs by mutableStateOf<Long?>(null)
        private set

    private var videoId: String? = null
    private var sending: Job? = null
    private val playing get() = player.state.value.video?.id

    init {
        scope.launch {
            player.state.map { it.video?.id }.distinctUntilChanged().collect {
                if (targetMs != null && it != videoId) {
                    cancel()
                    onDropped()
                }
            }
        }
    }

    /** One step further, longer the longer the key was held; false when there is nowhere to go yet. */
    fun step(forward: Boolean, heldMs: Long): Boolean {
        val (position, duration) = player.progress.value
        if (duration <= 0) return false
        val length = (STEP_MS * FASTER.pow((heldMs / 1_000).toInt())).toLong().coerceAtMost(duration)
        if (targetMs == null) videoId = playing
        targetMs = ((targetMs ?: position) + if (forward) length else -length).coerceIn(0, duration)
        sending?.cancel()
        sending = scope.launch {
            delay(STOPPED_MS)
            confirm()
            onSent()
        }
        return true
    }

    /** Goes there now. */
    fun confirm() {
        val target = targetMs
        cancel()
        if (target != null && playing == videoId) player.seekTo(target)
    }

    /** Stays where the video is. */
    fun cancel() {
        targetMs = null
        sending?.cancel()
    }
}
