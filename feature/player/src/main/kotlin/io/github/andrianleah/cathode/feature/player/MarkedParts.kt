package io.github.andrianleah.cathode.feature.player

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.andrianleah.cathode.core.model.Phase
import io.github.andrianleah.cathode.core.model.Player
import io.github.andrianleah.cathode.core.model.PlayerState
import io.github.andrianleah.cathode.core.model.Progress
import io.github.andrianleah.cathode.core.model.Segment
import io.github.andrianleah.cathode.core.model.SegmentKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch

/** Further back than this between two readings is a jump: sent to the end, the engine plays the last half second again. */
private const val BACK_MS = 1_000L

/** Further on than this, at normal speed, is one too: there are two readings a second. */
private const val ON_MS = 2_000L

/** Who jumps no further than this into a part has gone to its start. */
private const val INTO_MS = 2_000L

/** Parts no further apart than this are one jump: what is between them is not worth another wait. */
private const val APART_MS = 3_000L

/** A marked part that ends this near the video's end runs to it: where that is was marked by hand. */
private const val TO_THE_END_MS = 1_000L

/** How long it says what it has skipped. */
private const val SAID_MS = 3_000L

/** Whether what ends at [positionMs] runs to the end of the video. */
internal fun Progress.endsAt(positionMs: Long): Boolean = durationMs > 0 && positionMs >= durationMs - TO_THE_END_MS

/**
 * What becomes of the marked parts as the video plays: those of a kind that [skips] names are skipped, each once until the
 * player is left, when the video plays into them from their start and nobody is [aiming]; any other has a button.
 *
 * Whoever moves the video, a jump is known by the readings alone. A video opens at its start and only then goes to where
 * it was left: taken for a jump to the start of its outro, that would throw it to the next video. So until it has played
 * on, a jump is only where it opens; and what runs to the end is skipped only from its very start.
 */
@Stable
internal class MarkedParts(
    private val player: Player,
    private val scope: CoroutineScope,
    private val skips: () -> Set<SegmentKind>,
    private val aiming: () -> Boolean,
) {
    /** The part the video is in, unless it is, or is about to be, skipped. */
    var offered by mutableStateOf<Segment?>(null)
        private set

    /** What has just been skipped: of several in one jump, the first. */
    var skipped by mutableStateOf<Segment?>(null)
        private set

    private var videoId: String? = null
    /** What has been skipped, and in which video: one whose outro was goes on to the next, and you may go back for it. */
    private val done = mutableSetOf<Pair<String?, Segment>>()
    private var saying: Job? = null

    /** The last reading; null before the first. */
    private var last: Long? = null

    /** Where the stretch that plays now began, and whether by a jump in a video that was playing. */
    private var begun = 0L
    private var sought = false

    /** Whether two readings in a row have shown it playing on. */
    private var playsOn = false

    /** Where the last skip went to: the parts up to there offer nothing until the video goes back. */
    private var behind = 0L

    init {
        // Not combined, which could pair the parts of one video with the place in the next: both are read as they are now.
        scope.launch { merge(player.state, player.progress).collect { look(player.state.value, player.progress.value) } }
    }

    private fun look(state: PlayerState, progress: Progress) {
        if (state.video?.id != videoId) {
            videoId = state.video?.id
            saying?.cancel()
            skipped = null
            opens()
        }
        // Without a length there is no media: a video is about to open, this one again perhaps.
        if (progress.durationMs <= 0) {
            opens()
            offered = null
            return
        }
        follow(progress.positionMs, state)

        val due = state.segments.filter { it.isDue(progress) }
        val now = due.firstOrNull()?.takeIf { it.startMs <= progress.positionMs }
        offered = state.segments.shown().at(progress.positionMs)
            ?.takeIf { now == null && it.endMs.coerceAtMost(progress.durationMs) > behind }
        if (now != null && playsOn && state.phase == Phase.Playing && !aiming()) skip(now, due, progress)
    }

    private fun opens() {
        last = null
        begun = 0
        sought = false
        playsOn = false
        behind = 0
    }

    private fun follow(positionMs: Long, state: PlayerState) {
        val step = positionMs - (last ?: 0)
        if (step < -BACK_MS || step > ON_MS * state.speed) {
            if (step < 0) behind = 0
            begun = positionMs
            sought = sought || playsOn
            playsOn = false
        } else if (last != null && step > 0 && state.phase == Phase.Playing) {
            playsOn = true
        }
        last = positionMs
    }

    /** Whether it is to be skipped, now or once the video gets there. */
    private fun Segment.isDue(progress: Progress): Boolean {
        val into = if (sought && !progress.endsAt(endMs)) INTO_MS else 0
        return endMs > progress.positionMs && begun <= startMs + into && kind in skips() && (videoId to this) !in done
    }

    /** Goes past [part], and those [due] that it runs into. */
    private fun skip(part: Segment, due: List<Segment>, progress: Progress) {
        var end = part.endMs
        for (next in due) if (next.startMs <= end + APART_MS) {
            end = maxOf(end, next.endMs)
            done += videoId to next
        }
        // Never the next video: this one ends by itself, and what is read beside it is waited for.
        behind = if (progress.endsAt(end)) progress.durationMs else end
        player.seekTo(behind)
        skipped = part
        saying?.cancel()
        saying = scope.launch {
            delay(SAID_MS)
            skipped = null
        }
    }
}
