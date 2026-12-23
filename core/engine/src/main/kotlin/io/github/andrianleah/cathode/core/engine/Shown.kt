package io.github.andrianleah.cathode.core.engine

import com.google.android.exoplayer2.Player as Exo
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup
import io.github.andrianleah.cathode.core.model.About
import io.github.andrianleah.cathode.core.model.PlayerState
import io.github.andrianleah.cathode.core.model.Progress
import io.github.andrianleah.cathode.core.model.Quality
import io.github.andrianleah.cathode.core.model.Segment
import io.github.andrianleah.cathode.core.model.Tracks
import io.github.andrianleah.cathode.core.model.Video
import io.github.andrianleah.cathode.core.model.YourSide
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** What the engine and its player are at now, asked for as something changes. */
internal interface Playing {
    val video: EngineVideo?

    /** ExoPlayer's; idle while there is no player. */
    val playbackState: Int

    /** Whether it plays once it can. */
    val playWhenReady: Boolean
}

/** What Cathode's player shows, made of what the engine says as it goes from one video to the next. */
internal class Shown(private val playing: Playing, private val suggestions: Suggestions) {
    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    private val _progress = MutableStateFlow(Progress())
    val progress: StateFlow<Progress> = _progress.asStateFlow()

    private val _caption = MutableStateFlow("")
    val caption: StateFlow<String> = _caption.asStateFlow()

    /** Whether the engine has opened media for this video. */
    private var opened = false

    /** Whether that has been ready to play. */
    private var begun = false

    /** Why the engine has none to open: see [excuseIn]. */
    private var excuse: String? = null

    /** Whether the engine's rows are still the ones of the video before. */
    private var oldSuggestions = false
    private var browsing = false
    private val captions = Captions()

    /** The row this video came from: it knows it only while something holds it, and plays on in it. */
    @Suppress("unused")
    private var row: VideoGroup? = null

    fun onNewVideo() {
        opened = false
        begun = false
        excuse = null
        oldSuggestions = true
        clearCaption()
        _progress.value = Progress()
        _state.update { PlayerState(speed = it.speed, upNext = it.upNext.takeIf { browsing }) }
    }

    /** The engine has a video, or knows more of the one it had. */
    fun onVideo() {
        val video = playing.video ?: return
        row = video.group
        _state.update { it.copy(video = video.playing(excuse), live = video.isLive) }
        showPhase()
    }

    /** Media is about to open. */
    fun onOpen() {
        opened = true
        begun = false
        excuse = null
        onVideo()
    }

    /** The engine shows [title] in place of the video's. */
    fun onTitle(title: String?) {
        excuse = playing.video?.excuseIn(title) ?: return
        onVideo()
    }

    /** The player has gone on to another state; nothing else says that a video has begun, as the last one may still play. */
    fun onPlayer() {
        if (playing.playbackState == Exo.STATE_READY) begun = true
        showPhase()
    }

    private fun showPhase() {
        val phase = playerPhase(playing.video?.isUnplayable == true, excuse, opened, begun, playing.playbackState, playing.playWhenReady)
        _state.update { it.copy(phase = phase) }
    }

    fun onAspect(ratio: Float) {
        if (ratio > 0) _state.update { it.copy(aspect = ratio) }
    }

    /** Before this video's media opens, the player still draws the one before. */
    fun onPicture() {
        if (opened) _state.update { it.copy(hasPicture = true) }
    }

    fun onSpeed(speed: Float) = _state.update { it.copy(speed = speed) }

    fun onTracks(quality: Quality, audio: Tracks, captions: Tracks) =
        _state.update { it.copy(quality = quality, audio = audio, captions = captions) }

    fun onYours(yours: YourSide) = _state.update { it.copy(yours = yours) }

    fun onSaved(saved: Boolean) = _state.update { it.copy(saved = saved) }

    /**
     * What the service says of [videoId]; without one it is the video that plays, as the engine drops what it asked about
     * the one before. It says it again now and then: the comments and the chat are then the ones that may be open.
     */
    fun onAbout(videoId: String?, about: About) {
        if (videoId != null && videoId != playing.video?.videoId) return
        _state.update { state ->
            val open = state.about
            state.copy(
                about = about.copy(
                    comments = about.comments?.let { open?.comments ?: it },
                    chat = about.chat?.let { open?.chat ?: it },
                ),
            )
        }
    }

    fun onSegments(found: List<Segment>) = _state.update { it.copy(segments = found) }

    /** Before this video's media opens, the player is still in the one before. */
    fun onProgress(positionMs: Long, durationMs: Long, bufferedMs: Long) {
        if (opened) _progress.value = Progress(positionMs.coerceAtLeast(0), durationMs.coerceAtLeast(0), bufferedMs.coerceAtLeast(0))
    }

    fun onCues(said: List<String>) {
        _caption.value = captions.show(said, automatic = state.value.captions.chosen?.automatic == true)
    }

    fun clearCaption() {
        captions.clear()
        _caption.value = ""
    }

    fun onSuggestions() {
        oldSuggestions = false
        showSuggestions()
    }

    fun browsing(upNext: Boolean) {
        browsing = upNext
        showSuggestions()
    }

    /** Up next stays as it is while it is open: the engine changes its rows with every video. */
    private fun showSuggestions() = _state.update {
        when {
            oldSuggestions -> if (browsing) it else it.copy(upNext = null)
            browsing -> it.copy(chapters = suggestions.chapters)
            else -> it.copy(chapters = suggestions.chapters, upNext = suggestions.upNext(playing.video?.videoId))
        }
    }
}
