package io.github.andrianleah.cathode.core.testing

import io.github.andrianleah.cathode.core.model.Opinion
import io.github.andrianleah.cathode.core.model.Player
import io.github.andrianleah.cathode.core.model.PlayerState
import io.github.andrianleah.cathode.core.model.PlaylistChoice
import io.github.andrianleah.cathode.core.model.Preview
import io.github.andrianleah.cathode.core.model.Progress
import io.github.andrianleah.cathode.core.model.Track
import io.github.andrianleah.cathode.core.model.Video
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf

/** A player that says what a test sets, and lists in [calls] what it was asked; it changes nothing by itself. */
class FakePlayer(state: PlayerState = PlayerSamples.video, progress: Progress = PlayerSamples.progress) : Player {
    override val state = MutableStateFlow(state)
    override val progress = MutableStateFlow(progress)
    override val caption = MutableStateFlow("")

    /** Each as its name and what it was given: "play", "seekTo 5000". */
    val calls = mutableListOf<String>()

    /** What [preview] answers. */
    var previews: suspend (Long) -> Preview? = { null }

    /** What [playlists] gives. */
    var yourPlaylists: Flow<List<PlaylistChoice>> = flowOf(PlayerSamples.playlists)

    override fun play() = called("play")
    override fun pause() = called("pause")
    override fun tryAgain() = called("tryAgain")
    override fun seekTo(positionMs: Long) = called("seekTo $positionMs")
    override fun previous() = called("previous")
    override fun next() = called("next")
    override fun open(video: Video) = called("open ${video.id}")
    override fun browsing(upNext: Boolean) = called("browsing $upNext")
    override fun setQuality(height: Int?) = called("setQuality $height")
    override fun setSpeed(speed: Float) = called("setSpeed $speed")
    override fun setAudio(track: Track) = called("setAudio ${track.id}")
    override fun setCaptions(track: Track?) = called("setCaptions ${track?.id}")
    override fun setSubscribed(subscribed: Boolean) = called("setSubscribed $subscribed")
    override fun setOpinion(opinion: Opinion) = called("setOpinion $opinion")
    override fun playlists() = yourPlaylists
    override fun setSaved(playlist: PlaylistChoice, saved: Boolean) = called("setSaved ${playlist.id} $saved")
    override fun reading(beside: Boolean) = called("reading $beside")
    override suspend fun preview(positionMs: Long): Preview? = previews(positionMs)

    private fun called(what: String) {
        calls += what
    }
}
