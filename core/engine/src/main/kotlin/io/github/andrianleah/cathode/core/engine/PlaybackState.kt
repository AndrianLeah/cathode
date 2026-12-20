package io.github.andrianleah.cathode.core.engine

enum class PlaybackStatus { Starting, Loading, Playing, Failed }

data class PlaybackState(
    val title: String = "",
    val status: PlaybackStatus = PlaybackStatus.Starting,
    val positionMs: Long = 0,
)
