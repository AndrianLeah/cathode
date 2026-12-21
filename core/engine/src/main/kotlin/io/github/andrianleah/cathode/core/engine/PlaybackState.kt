package io.github.andrianleah.cathode.core.engine

enum class PlaybackStatus { Starting, Loading, Playing, Upcoming, Failed }

data class PlaybackState(
    val videoId: String = "",
    val title: String = "",
    val status: PlaybackStatus = PlaybackStatus.Starting,
    val positionMs: Long = 0,
)

/**
 * The status to show. Failed only while the engine says the video cannot play (removed, private, 18+: it puts the
 * reason in the title). The error SmartTube's fixer holds is left to the fixer: SABR keeps one while PoToken
 * attestation is pending, which the fixer ignores for its first 58 s, and the video plays meanwhile. Upcoming for a
 * premiere or a live stream that has not started: there is nothing to play yet. Otherwise, what the engine last
 * showed through its progress bar.
 */
internal val playbackStatus:
    (unplayable: Boolean, upcoming: Boolean, fixerError: Throwable?, shown: PlaybackStatus) -> PlaybackStatus =
    { unplayable, upcoming, _, shown ->
        when {
            unplayable -> PlaybackStatus.Failed
            upcoming -> PlaybackStatus.Upcoming
            else -> shown
        }
    }
