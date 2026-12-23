package io.github.andrianleah.cathode.core.engine

import android.annotation.SuppressLint
import android.view.View
import androidx.activity.ComponentActivity
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.liskovsoft.smartyoutubetv2.common.R
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.manager.PlayerUI
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.ChatReceiver
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.SeekBarSegment
import com.liskovsoft.smartyoutubetv2.common.app.views.PlaybackView
import com.liskovsoft.smartyoutubetv2.common.exoplayer.controller.ExoPlayerController
import com.liskovsoft.smartyoutubetv2.common.exoplayer.selector.FormatItem
import io.github.andrianleah.cathode.core.model.Opinion
import io.github.andrianleah.cathode.core.model.YourSide
import java.io.InputStream

/** What the engine asks of [EnginePlayback] through its screen, beside what its controller and its rows do. */
internal interface ScreenHost {
    val isReady: Boolean
    var isBlocked: Boolean

    /** Another video, before the engine's controller knows it. */
    fun onNewVideo()

    /** The controller has a video, or knows more of the one it had. */
    fun onVideo()

    /** Media is about to open. */
    fun onOpen()
    fun onSuggestions()

    /** The engine shows [title] in place of the video's: see [excuseIn]. */
    fun onTitle(title: String?)

    /** The picture's proportions as the service gives them, before the first picture. */
    fun onAspect(ratio: Float)

    /** The service has said how whoever is signed in, or a visitor, stands with the video. */
    fun onYours(yours: YourSide)

    /** The engine has found the video in one of the playlists of whoever is signed in, or in none. */
    fun onSaved(saved: Boolean)
    fun restart()
    fun reload()
}

/**
 * The screen the engine's presenter talks to. Playback (its PlayerEngine) goes to `common`'s ExoPlayerController, as
 * SmartTube's PlaybackFragment does; of the drawing (its PlayerUI) only what Cathode's own player shows is kept.
 *
 * The engine keeps a view only if it can find its activity (BasePresenter.checkView): an Activity, a Fragment, or an
 * android.view.View made on the activity. A plain object would be dropped without a word.
 */
@SuppressLint("ViewConstructor")
internal class EngineScreen(
    private val activity: ComponentActivity,
    private val controller: ExoPlayerController,
    private val suggestions: Suggestions,
    private val host: ScreenHost,
) : View(activity), PlaybackView {
    private inline fun open(media: () -> Unit) {
        host.onOpen()
        media()
    }

    private inline fun change(rows: () -> Unit) {
        rows()
        host.onSuggestions()
    }

    // PlayerManager

    override fun setVideo(item: EngineVideo?) {
        // The same one again is a reload, or the engine knows more of it.
        if (item?.videoId != controller.video?.videoId) host.onNewVideo()
        controller.setVideo(item)
        host.onVideo()
    }
    override fun getVideo(): EngineVideo? = controller.video
    override fun finish() = activity.finish()
    override fun finishReally() = activity.finish()
    override fun showBackground(url: String?) = Unit
    override fun showBackgroundColor(colorResId: Int) = Unit
    override fun resetPlayerState() = controller.resetPlayerState()
    override fun isEmbed(): Boolean = false
    override fun isEmbedMuted(): Boolean = false

    // PlayerEngine

    override fun openSabr(formatInfo: MediaItemFormatInfo?) = open { controller.openSabr(formatInfo) }
    override fun openDash(formatInfo: MediaItemFormatInfo?) = open { controller.openDash(formatInfo) }
    override fun openDash(dashManifest: InputStream?) = open { controller.openDash(dashManifest) }
    override fun openDashUrl(dashManifestUrl: String?) = open { controller.openDashUrl(dashManifestUrl) }
    override fun openHlsUrl(hlsPlaylistUrl: String?) = open { controller.openHlsUrl(hlsPlaylistUrl) }
    override fun openUrlList(urlList: MutableList<String>?) = open { controller.openUrlList(urlList) }
    override fun openMerged(formatInfo: MediaItemFormatInfo?, hlsPlaylistUrl: String?) =
        open { controller.openMerged(formatInfo, hlsPlaylistUrl) }
    override fun openMerged(dashManifest: InputStream?, hlsPlaylistUrl: String?) =
        open { controller.openMerged(dashManifest, hlsPlaylistUrl) }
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
    override fun isEngineInitialized(): Boolean = host.isReady
    override fun restartEngine() = host.restart()
    override fun reloadPlayback() = host.reload()
    override fun blockEngine(block: Boolean) { host.isBlocked = block }
    override fun isEngineBlocked(): Boolean = host.isBlocked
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
    override fun setAspectRatio(ratio: Float) = host.onAspect(ratio)
    override fun setRotationAngle(angle: Int) = Unit
    override fun setVideoFlipEnabled(enabled: Boolean) = Unit
    override fun setVideoGravity(gravity: Int) = Unit
    override fun getUnthrownError(): Throwable? = controller.unthrownError

    // PlayerUI. Cathode's player says itself what it shows and when, so to the engine its controls are always hidden,
    // and so is Up next: while the engine's own is open it keeps the old video's chapters too (see browsing).

    override fun updateSuggestions(group: VideoGroup?) = change { suggestions.update(group) }
    override fun removeSuggestions(group: VideoGroup?) = change { suggestions.remove(group) }
    override fun clearSuggestions() = change { suggestions.clear() }
    override fun getSuggestionsIndex(group: VideoGroup?): Int = suggestions.indexOf(group)
    override fun getSuggestionsByIndex(index: Int): VideoGroup? = suggestions.at(index)
    override fun isSuggestionsEmpty(): Boolean = suggestions.isEmpty
    override fun focusSuggestedItem(index: Int) = Unit
    override fun focusSuggestedItem(video: EngineVideo?) = Unit
    override fun resetSuggestedPosition() = Unit
    override fun showOverlay(show: Boolean) = Unit
    override fun isOverlayShown(): Boolean = false
    override fun showSuggestions(show: Boolean) = Unit
    override fun isSuggestionsShown(): Boolean = false
    override fun showControls(show: Boolean) = Unit
    override fun isControlsShown(): Boolean = false
    override fun getButtonState(buttonId: Int): Int = 0

    /**
     * The engine tells how you stand with a video only by the buttons it lights. It puts them out for a new video, and
     * sets them again as the service tells of it: only then does the last of them follow.
     */
    override fun setButtonState(buttonId: Int, buttonState: Int) {
        if (buttonState == PlayerUI.BUTTON_ON) lit += buttonId else lit -= buttonId
        if (buttonId == R.id.action_afr) host.onYours(yours)
        if (buttonId == R.id.action_playlist_add) host.onSaved(buttonId in lit) // This one follows by itself, later.
    }
    private val lit = mutableSetOf<Int>()
    private val yours: YourSide
        get() = YourSide(
            subscribed = R.id.action_subscribe in lit,
            opinion = when {
                R.id.action_thumbs_up in lit -> Opinion.Liked
                R.id.action_thumbs_down in lit -> Opinion.Disliked
                else -> Opinion.None
            },
        )

    override fun setChannelIcon(iconUrl: String?) = Unit
    override fun setSeekPreviewTitle(title: String?) = Unit
    override fun setNextTitle(nextVideo: EngineVideo?) = Unit
    override fun showDebugInfo(show: Boolean) = Unit
    override fun showSubtitles(show: Boolean) = Unit
    override fun loadStoryboard() = Unit
    override fun setTitle(title: String?) = host.onTitle(title)
    override fun showProgressBar(show: Boolean) = Unit
    override fun setSeekBarSegments(segments: MutableList<SeekBarSegment>?) = Unit
    override fun updateEndingTime() = Unit
    override fun setChatReceiver(chatReceiver: ChatReceiver?) = Unit
}
