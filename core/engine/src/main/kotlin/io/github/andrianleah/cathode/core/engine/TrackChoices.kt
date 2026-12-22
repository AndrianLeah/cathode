package io.github.andrianleah.cathode.core.engine

import android.content.Context
import com.google.android.exoplayer2.trackselection.DefaultTrackSelector.SelectionOverride
import com.liskovsoft.smartyoutubetv2.common.exoplayer.controller.ExoPlayerController
import com.liskovsoft.smartyoutubetv2.common.exoplayer.selector.FormatItem
import com.liskovsoft.smartyoutubetv2.common.exoplayer.selector.TrackSelectorManager
import com.liskovsoft.smartyoutubetv2.common.exoplayer.versions.selector.RestoreTrackSelector
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerData
import io.github.andrianleah.cathode.core.model.Quality
import io.github.andrianleah.cathode.core.model.Track
import io.github.andrianleah.cathode.core.model.Tracks
import java.util.Locale

/**
 * The formats of the video that plays, as the choices a person has, and what they chose: for this video, and as the
 * engine keeps it for the next ones.
 */
internal class TrackChoices(private val context: Context, private val controller: ExoPlayerController) {
    private val kept: PlayerData get() = PlayerData.instance(context)
    private val locale: Locale get() = context.resources.configuration.locales[0]

    /** The one of the player that runs now. */
    var selector: RestoreTrackSelector? = null

    val quality: Quality
        get() = quality(controller.videoFormats, kept.getFormat(FormatItem.TYPE_VIDEO), kept.defaultVideoFormat)

    val audio: Tracks get() = audioTracks(controller.audioFormats, controller.audioFormat, locale)

    val captions: Tracks get() = captionTracks(controller.subtitleFormats, controller.subtitleFormat?.language, locale)

    fun setQuality(height: Int?) {
        val default = kept.defaultVideoFormat
        val format = if (height == null) default else heightPreset(height, like = default)
        kept.setFormat(format)
        controller.selectFormat(height?.let { controller.videoFormats?.uprightAt(it) } ?: format)
    }

    fun setAudio(track: Track) {
        val format = controller.audioFormats?.inLanguage(track.id, playing = controller.audioFormat) ?: return
        // None: every video in its own language.
        kept.audioLanguage = if (track.id.isOriginalLanguage) "" else track.id.languageCode
        controller.selectFormat(format)
    }

    fun setCaptions(track: Track?) {
        val format = controller.subtitleFormats?.firstOrNull { track != null && it.language == track.id }
        // The engine keeps whether a channel's videos show captions, and which ones were last read.
        controller.video?.channelId?.let { channel ->
            if (format == null) kept.disableSubtitlesPerChannel(channel) else kept.enableSubtitlesPerChannel(channel)
        }
        kept.setFormat(format ?: FormatItem.SUBTITLE_NONE)
        // To the engine "English" is also "English (auto-generated)", so that it would stay on the one it shows.
        controller.selectFormat(FormatItem.SUBTITLE_NONE)
        if (format == null) return
        controller.selectFormat(format)
        if (controller.subtitleFormat?.language != format.language) select(format)
    }

    /** Past the engine's search, which stops at the first language that begins alike ("English (United Kingdom)"). */
    private fun select(captions: FormatItem) {
        val selector = selector ?: return
        val renderer = TrackSelectorManager.RENDERER_INDEX_SUBTITLE
        val groups = selector.currentMappedTrackInfo?.getTrackGroups(renderer) ?: return
        val wanted = SelectionOverride(captions.track.groupIndex, captions.track.trackIndex)
        selector.setParameters(selector.buildUponParameters().setSelectionOverride(renderer, groups, wanted))
    }
}
