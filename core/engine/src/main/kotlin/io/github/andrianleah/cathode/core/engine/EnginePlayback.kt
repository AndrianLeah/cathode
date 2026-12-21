package io.github.andrianleah.cathode.core.engine

import android.annotation.SuppressLint
import android.content.Context
import android.view.SurfaceView
import android.view.View
import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.exoplayer2.SimpleExoPlayer
import com.google.android.exoplayer2.trackselection.AdaptiveTrackSelection
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.ChatReceiver
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.SeekBarSegment
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter
import com.liskovsoft.smartyoutubetv2.common.app.views.PlaybackView
import com.liskovsoft.smartyoutubetv2.common.app.views.ViewManager
import com.liskovsoft.smartyoutubetv2.common.exoplayer.controller.ExoPlayerController
import com.liskovsoft.smartyoutubetv2.common.exoplayer.controller.PlayerView
import com.liskovsoft.smartyoutubetv2.common.exoplayer.other.ExoPlayerInitializer
import com.liskovsoft.smartyoutubetv2.common.exoplayer.selector.FormatItem
import com.liskovsoft.smartyoutubetv2.common.exoplayer.versions.renderer.CustomOverridesRenderersFactory
import com.liskovsoft.smartyoutubetv2.common.exoplayer.versions.selector.RestoreTrackSelector
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.InputStream

/**
 * SmartTube's player behind a Kotlin class. The activity that hosts it forwards its lifecycle calls here and gives it
 * the surface to draw on; the engine's PlaybackPresenter drives everything else.
 *
 * Playback (the engine's PlayerEngine) goes to `common`'s ExoPlayerController, as SmartTube's PlaybackFragment does;
 * the screen part (PlayerUI) only updates [state] or does nothing.
 */
class EnginePlayback(private val activity: ComponentActivity) {
    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private val presenter: PlaybackPresenter by lazy { PlaybackPresenter.instance(activity) }
    private lateinit var initializer: ExoPlayerInitializer
    private lateinit var controller: ExoPlayerController
    private var player: SimpleExoPlayer? = null
    private var surface: SurfaceView? = null
    private var engineBlocked = false

    /** Whether the engine has opened media for the current video. */
    private var mediaOpened = false

    // The engine keeps a view only if it can find its activity (BasePresenter.checkView): an Activity, a Fragment, or
    // an android.view.View made on the activity. A plain object would be dropped without a word. Lazy: a View needs the
    // activity's context, which it has only from onCreate.
    private val view by lazy { EngineView() }

    fun attachSurface(surface: SurfaceView) {
        this.surface = surface
        player?.setVideoSurfaceView(surface)
    }

    /** Whether this screen may talk to the engine's presenter: only the newest player screen may (see [Turn]). */
    private val hasTurn: Boolean get() = turn.isHeldBy(this)

    fun onCreate() {
        turn.take(this)
        initializer = ExoPlayerInitializer(activity)
        controller = ExoPlayerController(activity, presenter)
        presenter.setView(view) // calls back getVideo(): the controller must exist first
        presenter.onViewInitialized()
        activity.lifecycleScope.launch {
            activity.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    refresh()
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
        engineBlocked = false
    }

    fun onPause() {
        ViewManager.instance(activity).removeTop(activity)
        if (hasTurn) presenter.onViewPaused()
    }

    fun onStop() {
        if (!engineBlocked) releasePlayer()
    }

    /** The player goes even if the engine had blocked its release on stop: this screen will not come back. */
    fun onDestroy() {
        releasePlayer()
        if (hasTurn) presenter.onViewDestroyed()
        turn.leave(this)
    }

    private fun refresh() {
        if (!::controller.isInitialized) return
        val video = controller.video
        val status = playbackStatus(
            video?.isUnplayable == true,
            video?.isUpcoming == true,
            mediaOpened,
            controller.unthrownError,
            shownStatus,
        )
        val position = if (player != null) controller.positionMs else null
        _state.update { current ->
            current.copy(
                videoId = video?.videoId ?: current.videoId,
                status = status,
                positionMs = position ?: current.positionMs,
            )
        }
    }

    /** The status the engine last showed through its progress bar. */
    private var shownStatus = PlaybackStatus.Starting

    /** A blank title never replaces one: the engine sets the reason a video cannot play, then a video with no title. */
    private fun setTitle(title: String?) {
        if (!title.isNullOrBlank()) _state.update { it.copy(title = title) }
    }

    private fun setStatus(status: PlaybackStatus) {
        shownStatus = status
        _state.update { if (it.status == PlaybackStatus.Failed) it else it.copy(status = status) }
    }

    private fun initializePlayer() {
        if (player != null) return
        val trackSelector = RestoreTrackSelector(AdaptiveTrackSelection.Factory())
        controller.setTrackSelector(trackSelector)
        val created = initializer.createPlayer(activity, CustomOverridesRenderersFactory(activity), trackSelector)
        surface?.let(created::setVideoSurfaceView)
        player = created
        controller.setPlayer(created)
        controller.setPlayerView(object : PlayerView {
            override fun setQualityInfo(info: String?) = Unit
            override fun setVideo(video: Video?) = setTitle(video?.title)
        })
        if (hasTurn) {
            presenter.setView(view)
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
    }

    /** Called before media opens: SmartTube's ErrorFixerController may have just switched the data source to Cronet. */
    private fun guard() = DataSourceGuard.enforce(activity)

    /** Every way the engine opens media goes through here: guarded, and remembered for the Upcoming status. */
    private inline fun openMedia(open: () -> Unit) {
        guard()
        mediaOpened = true
        open()
    }

    @SuppressLint("ViewConstructor")
    private inner class EngineView : View(activity), PlaybackView {
        // PlayerManager

        override fun setVideo(item: Video?) {
            // A new video starts over; the same one again (a reload) keeps what it had.
            if (item?.videoId != controller.video?.videoId) {
                mediaOpened = false
                shownStatus = PlaybackStatus.Starting
            }
            controller.setVideo(item)
            setTitle(item?.title)
        }
        override fun getVideo(): Video? = controller.video
        override fun finish() = activity.finish()
        override fun finishReally() = activity.finish()
        override fun showBackground(url: String?) = Unit
        override fun showBackgroundColor(colorResId: Int) = Unit
        override fun resetPlayerState() = controller.resetPlayerState()
        override fun isEmbed(): Boolean = false
        override fun isEmbedMuted(): Boolean = false

        // PlayerEngine: playback goes to common's controller, every open through openMedia

        override fun openSabr(formatInfo: MediaItemFormatInfo?) = openMedia { controller.openSabr(formatInfo) }
        override fun openDash(formatInfo: MediaItemFormatInfo?) = openMedia { controller.openDash(formatInfo) }
        override fun openDash(dashManifest: InputStream?) = openMedia { controller.openDash(dashManifest) }
        override fun openDashUrl(dashManifestUrl: String?) = openMedia { controller.openDashUrl(dashManifestUrl) }
        override fun openHlsUrl(hlsPlaylistUrl: String?) = openMedia { controller.openHlsUrl(hlsPlaylistUrl) }
        override fun openUrlList(urlList: MutableList<String>?) = openMedia { controller.openUrlList(urlList) }
        override fun openMerged(formatInfo: MediaItemFormatInfo?, hlsPlaylistUrl: String?) =
            openMedia { controller.openMerged(formatInfo, hlsPlaylistUrl) }
        override fun openMerged(dashManifest: InputStream?, hlsPlaylistUrl: String?) =
            openMedia { controller.openMerged(dashManifest, hlsPlaylistUrl) }
        override fun getPositionMs(): Long = controller.positionMs
        override fun setPositionMs(positionMs: Long) { controller.positionMs = positionMs }
        override fun getDurationMs(): Long = controller.durationMs
        override fun setPlayWhenReady(play: Boolean) { controller.playWhenReady = play }
        override fun getPlayWhenReady(): Boolean = controller.playWhenReady
        override fun isPlaying(): Boolean = controller.isPlaying
        override fun isLoading(): Boolean = controller.isLoading
        override fun getVideoFormats(): MutableList<FormatItem>? = controller.videoFormats
        override fun getAudioFormats(): MutableList<FormatItem>? = controller.audioFormats
        override fun getSubtitleFormats(): MutableList<FormatItem>? = controller.subtitleFormats
        override fun setFormat(option: FormatItem?) = controller.selectFormat(option)
        override fun getVideoFormat(): FormatItem? = controller.videoFormat
        override fun getAudioFormat(): FormatItem? = controller.audioFormat
        override fun getSubtitleFormat(): FormatItem? = controller.subtitleFormat
        override fun isEngineInitialized(): Boolean = player != null
        override fun restartEngine() {
            guard()
            releasePlayer()
            initializePlayer()
        }
        override fun reloadPlayback() {
            guard()
            if (player != null) {
                presenter.onEngineReleased()
                presenter.onEngineInitialized()
            }
        }
        override fun blockEngine(block: Boolean) { engineBlocked = block }
        override fun isEngineBlocked(): Boolean = engineBlocked
        override fun isInPIPMode(): Boolean = false
        override fun containsMedia(): Boolean = controller.containsMedia()
        override fun setSpeed(speed: Float) { controller.speed = speed }
        override fun getSpeed(): Float = controller.speed
        override fun setPitch(pitch: Float) { controller.pitch = pitch }
        override fun getPitch(): Float = controller.pitch
        override fun setVolume(volume: Float) { controller.volume = volume }
        override fun getVolume(): Float = controller.volume
        override fun setResizeMode(mode: Int) = Unit
        override fun getResizeMode(): Int = 0
        override fun setZoomPercents(percents: Int) = Unit
        override fun setAspectRatio(ratio: Float) = Unit
        override fun setRotationAngle(angle: Int) = Unit
        override fun setVideoFlipEnabled(enabled: Boolean) = Unit
        override fun setVideoGravity(gravity: Int) = Unit
        override fun getUnthrownError(): Throwable? = controller.unthrownError

        // PlayerUI: what a real screen will draw; for now only the title and the status

        override fun updateSuggestions(group: VideoGroup?) = Unit
        override fun removeSuggestions(group: VideoGroup?) = Unit
        override fun getSuggestionsIndex(group: VideoGroup?): Int = -1
        override fun getSuggestionsByIndex(index: Int): VideoGroup? = null
        override fun focusSuggestedItem(index: Int) = Unit
        override fun focusSuggestedItem(video: Video?) = Unit
        override fun resetSuggestedPosition() = Unit
        override fun isSuggestionsEmpty(): Boolean = true
        override fun clearSuggestions() = Unit
        override fun showOverlay(show: Boolean) = Unit
        override fun isOverlayShown(): Boolean = false
        override fun showSuggestions(show: Boolean) = Unit
        override fun isSuggestionsShown(): Boolean = false
        override fun showControls(show: Boolean) = Unit
        override fun isControlsShown(): Boolean = false
        override fun getButtonState(buttonId: Int): Int = 0
        override fun setButtonState(buttonId: Int, buttonState: Int) = Unit
        override fun setChannelIcon(iconUrl: String?) = Unit
        override fun setSeekPreviewTitle(title: String?) = Unit
        override fun setNextTitle(nextVideo: Video?) = Unit
        override fun showDebugInfo(show: Boolean) = Unit
        override fun showSubtitles(show: Boolean) = Unit
        override fun loadStoryboard() = Unit
        override fun setTitle(title: String?) = this@EnginePlayback.setTitle(title)
        override fun showProgressBar(show: Boolean) = setStatus(if (show) PlaybackStatus.Loading else PlaybackStatus.Playing)
        override fun setSeekBarSegments(segments: MutableList<SeekBarSegment>?) = Unit
        override fun updateEndingTime() = Unit
        override fun setChatReceiver(chatReceiver: ChatReceiver?) = Unit
    }

    companion object {
        private const val REFRESH_MS = 500L
        private val turn = Turn<EnginePlayback>()

        /** Opens a video in the player screen registered with [EngineSetup.install]. */
        fun open(context: Context, videoId: String) {
            PlaybackPresenter.instance(context).openVideo(videoId)
        }
    }
}
