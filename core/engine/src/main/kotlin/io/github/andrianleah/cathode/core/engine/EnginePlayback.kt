package io.github.andrianleah.cathode.core.engine

import android.app.Activity
import android.content.Context
import android.os.Build
import android.view.SurfaceView
import android.view.WindowManager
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
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemMetadata
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers.VideoLoaderController
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter
import com.liskovsoft.smartyoutubetv2.common.app.views.ViewManager
import com.liskovsoft.smartyoutubetv2.common.exoplayer.controller.ExoPlayerController
import com.liskovsoft.smartyoutubetv2.common.exoplayer.controller.PlayerView
import com.liskovsoft.smartyoutubetv2.common.exoplayer.other.ExoPlayerInitializer
import com.liskovsoft.smartyoutubetv2.common.exoplayer.versions.renderer.CustomOverridesRenderersFactory
import com.liskovsoft.smartyoutubetv2.common.exoplayer.versions.selector.RestoreTrackSelector
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager
import io.github.andrianleah.cathode.core.model.Opinion
import io.github.andrianleah.cathode.core.model.Player
import io.github.andrianleah.cathode.core.model.PlayerState
import io.github.andrianleah.cathode.core.model.PlaylistChoice
import io.github.andrianleah.cathode.core.model.Preview
import io.github.andrianleah.cathode.core.model.Progress
import io.github.andrianleah.cathode.core.model.Track
import io.github.andrianleah.cathode.core.model.Video
import io.github.andrianleah.cathode.core.model.VideoList.Kind
import io.github.andrianleah.cathode.core.model.YourSide
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException
import com.google.android.exoplayer2.Player as Exo

/**
 * SmartTube's player behind Cathode's [Player]. The activity that hosts it forwards its lifecycle calls here and gives
 * it the surface to draw on; the engine's PlaybackPresenter drives everything else, through an [EngineScreen].
 */
class EnginePlayback(private val activity: ComponentActivity) : Player {
    private val suggestions = Suggestions(askMore = { presenter.onScrollEnd(it) })
    private val shown = Shown(Now(), suggestions)
    override val state: StateFlow<PlayerState> get() = shown.state
    override val progress: StateFlow<Progress> get() = shown.progress
    override val caption: StateFlow<String> get() = shown.caption

    private val presenter: PlaybackPresenter by lazy { presenter(activity) }

    /** A player that has been stopped or has no more to play: the engine's controller stops some videos at their end. */
    private val end by lazy { HeldEnd(presenter) { (player?.playbackState ?: Exo.STATE_IDLE) in listOf(Exo.STATE_ENDED, Exo.STATE_IDLE) } }
    private lateinit var initializer: ExoPlayerInitializer
    private lateinit var controller: ExoPlayerController
    private lateinit var tracks: TrackChoices
    private val channels = ChannelChoices(activity)
    private lateinit var screen: EngineScreen
    private var player: SimpleExoPlayer? = null
    private var surface: SurfaceView? = null

    private val storyboards = Storyboards(activity.lifecycleScope) { id ->
        withContext(Dispatchers.IO) { service.getStoryboard(id) }
    }
    private var segments: Job? = null
    private val opinions = Opinions(sending, show = shown::onYours, changed = { changed.tryEmit(it) })
    private val saves = Saves(sending, show = shown::onSaved, changed = { changed.tryEmit(it) })

    private val comments = EngineComments({ YouTubeServiceManager.instance().commentsService })
    private val chat = EngineChat(EngineChatDoor())

    private val service get() = YouTubeServiceManager.instance().mediaItemService

    /** Whether this screen may talk to the engine's presenter: only the newest player screen may (see [Turn]). */
    private val hasTurn: Boolean get() = turn.isHeldBy(this)

    // The screen's life

    fun attachSurface(surface: SurfaceView) {
        this.surface = surface
        player?.setVideoSurfaceView(surface)
    }

    /** False with nothing to play, as when Android makes the screen of an app it had ended again: then close it. */
    fun onCreate(): Boolean {
        if (!gate.hasVideo) return false
        onNewIntent()
        turn.take(this)
        initializer = ExoPlayerInitializer(activity)
        controller = ExoPlayerController(activity, end)
        tracks = TrackChoices(activity, controller, channels, EngineLanguage::locale)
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
        return true
    }

    /** The engine opens the screen, which may be there already. A TV that is off comes on for a cast, and for nothing else. */
    fun onNewIntent() = activity.comeOn(gate.byPhone)

    fun onStart() {
        initializePlayer()
    }

    // The engine's view stack must know the player is in front, as SmartTube's screens tell it (LeanbackActivity
    // .onResume): then ViewManager.startView finds it there and a second openVideo plays in this screen instead of
    // opening another. It must forget it once the player leaves the front, or startView would think a closed player
    // is still there and open nothing.
    fun onResume() {
        gate.onShown()
        ViewManager.instance(activity).addTop(activity)
        if (hasTurn) presenter.onViewResumed()
        blocked = false
    }

    fun onPause() {
        if (hasTurn) gate.onLeft(forGood = activity.isFinishing)
        ViewManager.instance(activity).removeTop(activity)
        if (hasTurn) presenter.onViewPaused()
    }

    fun onStop() {
        if (!blocked) releasePlayer()
    }

    /** The player goes even if the engine had blocked its release on stop: this screen will not come back. */
    fun onDestroy() {
        releasePlayer()
        if (hasTurn) presenter.leave(forGood = activity.isFinishing)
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
        end.forget()
        tracks.selector = null
        shown.onPlayer()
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

    /**
     * The engine does so by itself, but where it would have SmartTube start again, which nothing here does: for a video
     * that stalls as it begins, and then the first time that the TV is offline.
     */
    override fun tryAgain() {
        if (hasTurn) presenter.getController(VideoLoaderController::class.java)?.reloadVideo()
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

    override fun browsing(upNext: Boolean) = shown.browsing(upNext)

    override fun setQuality(height: Int?) {
        tracks.setQuality(height)
        showTracks()
    }

    /** The engine keeps it for the channel. */
    override fun setSpeed(speed: Float) {
        controller.speed = speed
        channels.setSpeed(controller.video, speed)
    }

    override fun setAudio(track: Track) {
        tracks.setAudio(track)
        showTracks()
    }

    override fun setCaptions(track: Track?) {
        tracks.setCaptions(track)
        shown.clearCaption()
        showTracks()
    }

    override fun setSubscribed(subscribed: Boolean) = opinions.setSubscribed(subscribed)

    override fun setOpinion(opinion: Opinion) = opinions.setOpinion(opinion)

    override fun playlists(): Flow<List<PlaylistChoice>> = saves.playlists()

    override fun setSaved(playlist: PlaylistChoice, saved: Boolean) = saves.setSaved(playlist, saved)

    override fun reading(beside: Boolean) {
        end.held = beside
    }

    override suspend fun preview(positionMs: Long): Preview? {
        val video = state.value.video ?: return null
        if (state.value.live) return null
        return storyboards.of(video.id)?.previewAt(positionMs, progress.value.durationMs)
    }

    // What it shows

    private fun showProgress() {
        val player = player ?: return
        shown.onProgress(controller.positionMs, controller.durationMs, player.bufferedPosition)
    }

    private fun showTracks() = shown.onTracks(tracks.quality, tracks.audio, tracks.captions)

    private fun onMetadata(metadata: MediaItemMetadata) = shown.onAbout(
        metadata.videoId,
        metadata.toAbout(EngineLanguage.locale, comments::of, chat::of),
    )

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
            shown.onSegments(found.orEmpty().toSegments())
        }
    }

    private inner class Now : Playing {
        override val video: EngineVideo? get() = controller.video
        override val playbackState: Int get() = player?.playbackState ?: Exo.STATE_IDLE
        override val playWhenReady: Boolean get() = player?.playWhenReady == true
    }

    private inner class Host : ScreenHost {
        override val isReady: Boolean get() = player != null
        override var isBlocked: Boolean by ::blocked

        override fun onNewVideo() {
            segments?.cancel()
            segments = null
            opinions.onNewVideo()
            saves.onNewVideo()
            end.forget()
            shown.onNewVideo()
        }

        /** What waits for the channel is kept here: next, the engine puts back what it has for it. */
        override fun onVideo() {
            channels.onVideo(controller.video)
            shown.onVideo()
        }

        /**
         * SmartTube's ErrorFixerController may have just switched the data source to Cronet, or made the languages anew:
         * guarded at every open.
         */
        override fun onOpen() {
            DataSourceGuard.enforce(activity)
            EngineLanguage.keep(activity)
            shown.onOpen()
            loadSegments()
            changed.tryEmit(Kind.History)
        }

        override fun onSuggestions() = shown.onSuggestions()

        override fun onTitle(title: String?) = shown.onTitle(title)

        override fun onAspect(ratio: Float) = shown.onAspect(ratio)

        override fun onYours(yours: YourSide) {
            val video = controller.video ?: return
            if (YouTubeServiceManager.instance().signInService.isSigned) {
                val item = video.toMediaItem()
                opinions.onKnown(video.videoId, yours, EngineRequests(service, item))
                saves.onVideo(video.videoId, EngineSaves(service, item))
            }
        }

        override fun onSaved(saved: Boolean) = saves.onKnown(saved)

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
            shown.onPlayer()
            showProgress()
        }

        override fun onTracksChanged(trackGroups: TrackGroupArray, trackSelections: TrackSelectionArray) = showTracks()

        override fun onPlaybackParametersChanged(parameters: PlaybackParameters) = shown.onSpeed(parameters.speed)

        override fun onVideoSizeChanged(width: Int, height: Int, rotation: Int, pixelRatio: Float) {
            if (height > 0) shown.onAspect(width * pixelRatio / height)
        }

        override fun onRenderedFirstFrame() = shown.onPicture()

        override fun onCues(cues: List<Cue>) = shown.onCues(cues.mapNotNull { it.text?.toString() })
    }

    companion object {
        private const val REFRESH_MS = 500L
        private val turn = Turn<EnginePlayback>()

        /** One for all player screens: the engine tells the presenter's listeners, and has no way to leave them. */
        private val ear = EngineEar(hear = { turn.holder?.onMetadata(it) }, asked = { gate.onAsked(it) })

        internal val gate = PlayerGate()

        /** Whether a player's screen is there, if only to close. */
        internal val hasScreen: Boolean get() = turn.holder != null

        /** The engine's presenter, heard from its first video on. */
        internal fun presenter(context: Context) = PlaybackPresenter.instance(context).also(ear::joinTo)

        /** For what is asked of the service just before the player closes. */
        private val sending = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

        /** Opens a video in the player screen registered with [EngineSetup.install]. */
        fun open(context: Context, video: Video) = presenter(context).openVideo(video.toEngine())

        /** Opens a video for a script, which knows only its id (see [forScript]). */
        fun open(context: Context, videoId: String) = presenter(context).openVideo(forScript(videoId))
    }
}

/**
 * What a script plays: neither it nor what plays after it, until the player is left, joins the history of who is signed in.
 */
internal fun forScript(videoId: String): EngineVideo = EngineVideo.from(videoId).apply { incognito = true }

/** Tells the engine as SmartTube's own player does: only when left [forGood] does it forget what was for this session alone. */
internal fun PlaybackPresenter.leave(forGood: Boolean) {
    if (forGood) onFinish()
    onViewDestroyed()
}

/** Whether the TV comes on by itself for this activity. */
internal fun Activity.comeOn(on: Boolean) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
        setShowWhenLocked(on)
        setTurnScreenOn(on)
    } else {
        @Suppress("DEPRECATION")
        val flags = WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
        if (on) window.addFlags(flags) else window.clearFlags(flags)
    }
}
