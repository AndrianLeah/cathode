package io.github.andrianleah.cathode

import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.SystemClock
import io.github.andrianleah.cathode.core.model.Phase
import io.github.andrianleah.cathode.core.model.Player
import io.github.andrianleah.cathode.core.model.PlayerState
import io.github.andrianleah.cathode.core.model.Progress
import kotlin.math.abs
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/** How far Android's reckoning of the position may be off before it is told again. */
private const val OFF_MS = 1_000L

private const val ACTIONS = PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or
    PlaybackState.ACTION_STOP or PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS

/** The [player] as Android knows it, and through it the voice assistant and other remotes: what plays, and their orders. */
class PlayerSession(context: Context, private val player: Player) {
    internal val session = MediaSession(context, "player").apply { setCallback(Orders()) }

    /** Runs while the player is in front: only then do orders come here. */
    suspend fun follow() {
        session.isActive = true
        try {
            coroutineScope {
                launch {
                    combine(player.state, player.progress, ::metadata)
                        .distinctUntilChanged().collect(session::setMetadata)
                }
                combine(player.state, player.progress, ::playback)
                    .distinctUntilChanged(::saysTheSame).collect(session::setPlaybackState)
            }
        } finally {
            session.isActive = false
        }
    }

    fun release() = session.release()

    private inner class Orders : MediaSession.Callback() {
        override fun onPlay() = player.play()
        override fun onPause() = player.pause()
        override fun onStop() = player.pause()
        override fun onSkipToNext() = player.next()
        override fun onSkipToPrevious() = player.previous()

        override fun onSeekTo(pos: Long) {
            val duration = player.progress.value.durationMs
            if (duration > 0) player.seekTo(pos.coerceIn(0, duration))
        }
    }
}

private fun metadata(state: PlayerState, progress: Progress): MediaMetadata = MediaMetadata.Builder()
    .putString(MediaMetadata.METADATA_KEY_TITLE, state.video?.title)
    .putString(MediaMetadata.METADATA_KEY_ARTIST, state.video?.channel)
    // A live stream's grows all the time.
    .apply { if (progress.durationMs > 0 && !state.live) putLong(MediaMetadata.METADATA_KEY_DURATION, progress.durationMs) }
    .build()

private fun playback(state: PlayerState, progress: Progress): PlaybackState {
    val phase = state.phase
    val now = when (phase) {
        Phase.Loading -> PlaybackState.STATE_BUFFERING
        Phase.Playing -> PlaybackState.STATE_PLAYING
        Phase.Paused -> PlaybackState.STATE_PAUSED
        is Phase.Upcoming -> PlaybackState.STATE_STOPPED
        is Phase.Failed -> PlaybackState.STATE_ERROR
    }
    return PlaybackState.Builder()
        .setState(now, progress.positionMs, if (phase == Phase.Playing) state.speed else 0f, SystemClock.elapsedRealtime())
        .setActions(if (progress.durationMs > 0) ACTIONS or PlaybackState.ACTION_SEEK_TO else ACTIONS)
        .setErrorMessage((phase as? Phase.Failed)?.reason)
        .build()
}

/** Whether [new] is what Android works out from [old] by itself. */
private fun saysTheSame(old: PlaybackState, new: PlaybackState): Boolean {
    val moved = (new.lastPositionUpdateTime - old.lastPositionUpdateTime) * old.playbackSpeed
    return old.state == new.state && old.playbackSpeed == new.playbackSpeed && old.actions == new.actions &&
        old.errorMessage == new.errorMessage && abs(old.position + moved - new.position) <= OFF_MS
}
