package io.github.andrianleah.cathode.core.engine

import io.github.andrianleah.cathode.core.model.Phase
import com.google.android.exoplayer2.Player as Exo

/**
 * Why there is nothing to play, when [shown], the title the engine's loader gives its screen, says so: the service's
 * reason, which the engine keeps in place of this video's title, or nothing when the service gave none. The other
 * titles it gives are errors it goes on to mend: null.
 */
internal fun EngineVideo.excuseIn(shown: String?): String? = if (shown == null) "" else shown.takeIf { it == titleFull }

/**
 * What to show of a video. Failed only while the engine says it cannot play (removed, private, 18+): an error its fixer
 * holds is left to the fixer, which opens the video again, and SABR keeps one while the video plays. Upcoming for a
 * premiere or a live stream that has not begun: the engine has no media to open and gives an [excuse] instead. Of the
 * rest [engine], ExoPlayer's state, and [wanted], whether it plays once it can, tell; but the engine asks it to play
 * only a moment after it opened, so nothing is paused before it has [begun].
 */
internal fun playerPhase(
    unplayable: Boolean,
    excuse: String?,
    opened: Boolean,
    begun: Boolean,
    engine: Int,
    wanted: Boolean,
): Phase = when {
    unplayable -> Phase.Failed(excuse.orEmpty())
    !opened -> excuse?.let(Phase::Upcoming) ?: Phase.Loading
    !begun && engine != Exo.STATE_READY -> Phase.Loading
    engine == Exo.STATE_READY -> if (wanted) Phase.Playing else Phase.Paused
    engine == Exo.STATE_BUFFERING -> if (wanted) Phase.Loading else Phase.Paused
    engine == Exo.STATE_ENDED -> Phase.Paused
    else -> Phase.Loading
}
