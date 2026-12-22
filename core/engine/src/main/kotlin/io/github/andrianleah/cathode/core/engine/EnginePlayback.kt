package io.github.andrianleah.cathode.core.engine

import android.content.Context
import android.view.SurfaceView
import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.exoplayer2.PlaybackParameters
import com.google.android.exoplayer2.SimpleExoPlayer
import com.google.android.exoplayer2.source.TrackGroupArray
import com.google.android.exoplayer2.text.Cue
import com.google.android.exoplayer2.text.TextOutput
import com.google.android.exoplayer2.trackselection.AdaptiveTrackSelection
import com.google.android.exoplayer2.trackselection.TrackSelectionArray
import com.google.android.exoplayer2.video.VideoListener
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter
import com.liskovsoft.smartyoutubetv2.common.app.views.ViewManager
import com.liskovsoft.smartyoutubetv2.common.exoplayer.controller.ExoPlayerController
import com.liskovsoft.smartyoutubetv2.common.exoplayer.controller.PlayerView
import com.liskovsoft.smartyoutubetv2.common.exoplayer.other.ExoPlayerInitializer
import com.liskovsoft.smartyoutubetv2.common.exoplayer.versions.renderer.CustomOverridesRenderersFactory
import com.liskovsoft.smartyoutubetv2.common.exoplayer.versions.selector.RestoreTrackSelector
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager
import io.github.andrianleah.cathode.core.model.Player
import io.github.andrianleah.cathode.core.model.PlayerState
import io.github.andrianleah.cathode.core.model.Preview
import io.github.andrianleah.cathode.core.model.Progress
import io.github.andrianleah.cathode.core.model.Track
import io.github.andrianleah.cathode.core.model.Video
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException
import com.google.android.exoplayer2.Player as Exo

/**
 * SmartTube's player behind Cathode's [Player]. The activity that hosts it forwards its lifecycle calls here and gives
 * it the surface to draw on; the engine's PlaybackPresenter drives everything else, through an [EngineScreen].
 */
class EnginePlayback(private val activity: ComponentActivity) : Player {
    private val _state = MutableStateFlow(PlayerState())
    override val state: StateFlow<PlayerState> = _state.asStateFlow()

    private val _progress = MutableStateFlow(Progress())
    override val progress: StateFlow<Progress> = _progress.asStateFlow()

    private val _caption = MutableStateFlow("")
    override val caption: StateFlow<String> = _caption.asStateFlow()

    private val presenter: PlaybackPresenter by lazy { PlaybackPresenter.instance(activity) }
    private lateinit var initializer: ExoPlayerInitializer
    private lateinit var controller: ExoPlayerController
    private lateinit var tracks: TrackChoices
    private lateinit var screen: EngineScreen
    private var player: SimpleExoPlayer? = null
    private var surface: SurfaceView? = null

    /** Whether the engine has opened media for this video. */
    private var opened = false

    /** Whether that has shown a first picture. */
    private var begun = false

    /** Why the engine has none to open: see [excuseIn]. */
    private var excuse: String? = null

    private val suggestions = Suggestions(askMore = { presenter.onScrollEnd(it) })

    /** Whether the engine's rows are still the ones of the video before. */
    private var oldSuggestions = false
    private var browsing = false

    /** The row this video came from: it knows it only while something holds it, and plays on in it. */
    @Suppress("unused")
    private var row: VideoGroup? = null

    private val captions = Captions()
    private val storyboards = Storyboards(activity.lifecycleScope) { id ->
        withContext(Dispatchers.IO) { service.getStoryboard(id) }
    }
    private var segments: Job? = null

    private val service get() = YouTubeServiceManager.instance().mediaItemService

    /** Whether this screen may talk to the engine's presenter: only the newest player screen may (see [Turn]). */
    private val hasTurn: Boolean get() = turn.isHeldBy(this)

    // The screen's life

    fun attachSurface(surface: SurfaceView) {
        this.surface = surface
        player?.setVideoSurfaceView(surface)
    }

    fun onCreate() {
        turn.take(this)
        initializer = ExoPlayerInitializer(activity)
        controller = ExoPlayerController(activity, presenter)
        tracks = TrackChoices(activity, controller)
        screen = EngineScreen(activity, controller, suggestions, Host())
        presenter.setView(screen) // calls back getVideo(): the controller must exist first
        presenter.onViewInitialized()
        activity.lifecycleScope.launch {
            activity.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    showProgress()
                    delay(REFRESH_MS)
                }
            }
        }
    }

    fun onStart() {
        initializePlayer()
    }

    // The engine's view stack must know the player is in front, as SmartTube's screens tell it (LeanbackActivity
    // .onResume): then ViewManager.startView finds it there and a second openVideo plays in this screen instead of
    // opening another. It must forget it once the player leaves the front, or startView would think a closed player
    // is still there and open nothing.
    fun onResume() {
        ViewManager.instance(activity).addTop(activity)
        if (hasTurn) presenter.onViewResumed()
        blocked = false
    }

    fun onPause() {
        ViewManager.instance(activity).removeTop(activity)
        if (hasTurn) presenter.onViewPaused()
    }

    fun onStop() {
        if (!blocked) releasePlayer()
    }

    /** The player goes even if the engine had blocked its release on stop: this screen will not come back. */
    fun onDestroy() {
        releasePlayer()
        if (hasTurn) presenter.onViewDestroyed()
        turn.leave(this)
    }

    private var blocked = false

    private fun initializePlayer() {
        if (player != null) return
        val selector = RestoreTrackSelector(AdaptiveTrackSelection.Factory())
        controller.setTrackSelector(selector)
        tracks.selector = selector
        val created = initializer.createPlayer(activity, CustomOverridesRenderersFactory(activity), selector)
        surface?.let(created::setVideoSurfaceView)
        player = created
        controller.setPlayer(created)
        controller.setPlayerView(object : PlayerView {
            override fun setQualityInfo(info: String?) = Unit
            override fun setVideo(video: EngineVideo?) = Unit
        })
        // After the controller's own listener, so that what is read from the controller is already new.
        Listener().let {
            created.addListener(it)
            created.addVideoListener(it)
            created.addTextOutput(it)
        }
        if (hasTurn) {
            presenter.setView(screen)
            presenter.onEngineInitialized()
        }
    }

    /** Releases this screen's player; the presenter hears of it only from the newest screen, whose video it plays. */
    private fun releasePlayer() {
        if (player == null) return
        if (hasTurn) presenter.onEngineReleased()
        initializer.release()
        controller.release()
        player = null
        tracks.selector = null
        showPhase()
    }

    // What is asked of it

    override fun play() {
        if (!hasTurn) return
        if (player?.playbackState == Exo.STATE_ENDED) controller.positionMs = 0
        presenter.onPlayClicked()
        controller.playWhenReady = true
    }

    override fun pause() {
        if (!hasTurn) return
        presenter.onPauseClicked()
        controller.playWhenReady = false
    }

    override fun seekTo(positionMs: Long) {
        controller.positionMs = positionMs
        showProgress()
    }

    override fun previous() {
        if (hasTurn) presenter.onPreviousClicked()
        showProgress()
    }

    override fun next() {
        if (hasTurn) presenter.onNextClicked()
        showProgress()
    }

    /** The engine's own video knows its row, so that a playlist goes on. */
    override fun open(video: Video) {
        if (!hasTurn) return
        suggestions.find(video.id)?.let(presenter::onSuggestionItemClicked) ?: presenter.openVideo(video.id)
    }

    override fun browsing(upNext: Boolean) {
        browsing = upNext
        showSuggestions()
    }

    override fun setQuality(height: Int?) {
        tracks.setQuality(height)
        showTracks()
    }

    /** The engine keeps it for the channel. */
    override fun setSpeed(speed: Float) {
        controller.speed = speed
    }

    override fun setAudio(track: Track) {
        tracks.setAudio(track)
        showTracks()
    }

    override fun setCaptions(track: Track?) {
        tracks.setCaptions(track)
        clearCaption()
        showTracks()
    }

    override suspend fun preview(positionMs: Long): Preview? {
        val video = state.value.video ?: return null
        if (state.value.live) return null
        return storyboards.of(video.id)?.previewAt(positionMs, progress.value.durationMs)
    }

    // What it shows

    private fun showVideo() {
        val video = controller.video ?: return
        row = video.group
        _state.update { it.copy(video = video.playing(excuse), live = video.isLive) }
        showPhase()
    }

    private fun showPhase() {
        val phase = playerPhase(
            unplayable = controller.video?.isUnplayable == true,
            excuse = excuse,
            opened = opened,
            begun = begun,
            engine = player?.playbackState ?: Exo.STATE_IDLE,
            wanted = player?.playWhenReady == true,
        )
        _state.update { it.copy(phase = phase) }
    }

    /** Before its media opens, the player still has the video before. */
    private fun showProgress() {
        val player = player?.takeIf { opened } ?: return
        _progress.value = Progress(
            positionMs = controller.positionMs.coerceAtLeast(0),
            durationMs = controller.durationMs.coerceAtLeast(0),
            bufferedMs = player.bufferedPosition.coerceAtLeast(0),
        )
    }

    /** Up next stays as it is while it is open: the engine changes its rows with every video. */
    private fun showSuggestions() = _state.update {
        when {
            oldSuggestions -> if (browsing) it else it.copy(upNext = null)
            browsing -> it.copy(chapters = suggestions.chapters)
            else -> it.copy(chapters = suggestions.chapters, upNext = suggestions.upNext(controller.video?.videoId))
        }
    }

    private fun showTracks() =
        _state.update { it.copy(quality = tracks.quality, audio = tracks.audio, captions = tracks.captions) }

    private fun clearCaption() {
        captions.clear()
        _caption.value = ""
    }

    /** Asked for only once the media opens: before, nobody knows whether the video is live, which has none. */
    private fun loadSegments() {
        val video = controller.video?.takeUnless { it.isLive } ?: return
        if (segments != null) return
        segments = activity.lifecycleScope.launch {
            val found = try {
                withContext(Dispatchers.IO) { service.getSponsorSegments(video.videoId, MARKED_CATEGORIES) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null // no parts marked, or no answer: the video plays all the same
            }
            _state.update { it.copy(segments = found.orEmpty().toSegments()) }
        }
    }

    private inner class Host : ScreenHost {
        override val isReady: Boolean get() = player != null
        override var isBlocked: Boolean by ::blocked

        override fun onNewVideo() {
            opened = false
            begun = false
            excuse = null
            oldSuggestions = true
            segments?.cancel()
            segments = null
            clearCaption()
            _progress.value = Progress()
            _state.update { PlayerState(speed = it.speed, upNext = it.upNext.takeIf { browsing }) }
        }

        override fun onVideo() = showVideo()

        /** SmartTube's ErrorFixerController may have just switched the data source to Cronet: guarded at every open. */
        override fun onOpen() {
            DataSourceGuard.enforce(activity)
            opened = true
            begun = false
            excuse = null
            showVideo()
            loadSegments()
        }

        override fun onSuggestions() {
            oldSuggestions = false
            showSuggestions()
        }

        override fun onTitle(title: String?) {
            excuse = controller.video?.excuseIn(title) ?: return
            showVideo()
        }

        override fun onAspect(ratio: Float) {
            if (ratio > 0) _state.update { it.copy(aspect = ratio) }
        }

        override fun restart() {
            DataSourceGuard.enforce(activity)
            releasePlayer()
            initializePlayer()
        }

        override fun reload() {
            DataSourceGuard.enforce(activity)
            if (player != null) {
                presenter.onEngineReleased()
                presenter.onEngineInitialized()
            }
        }
    }

    private inner class Listener : Exo.EventListener, VideoListener, TextOutput {
        override fun onPlayerStateChanged(playWhenReady: Boolean, playbackState: Int) {
            if (playbackState == Exo.STATE_READY) begun = true
            showPhase()
            showProgress()
        }

        override fun onTracksChanged(trackGroups: TrackGroupArray, trackSelections: TrackSelectionArray) = showTracks()

        override fun onPlaybackParametersChanged(parameters: PlaybackParameters) =
            _state.update { it.copy(speed = parameters.speed) }

        override fun onVideoSizeChanged(width: Int, height: Int, rotation: Int, pixelRatio: Float) {
            if (height > 0) _state.update { it.copy(aspect = width * pixelRatio / height) }
        }

        override fun onCues(cues: List<Cue>) {
            val said = cues.mapNotNull { it.text?.toString() }
            _caption.value = captions.show(said, automatic = state.value.captions.chosen?.automatic == true)
        }
    }

    companion object {
        private const val REFRESH_MS = 500L
        private val turn = Turn<EnginePlayback>()

        /** Opens a video in the player screen registered with [EngineSetup.install]. */
        fun open(context: Context, video: Video) = PlaybackPresenter.instance(context).openVideo(video.toEngine())

        /** Opens a video of which only the id is known. */
        fun open(context: Context, videoId: String) = PlaybackPresenter.instance(context).openVideo(videoId)
    }
}
