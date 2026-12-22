package io.github.andrianleah.cathode.core.engine

import android.content.Context
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerData

/**
 * What the engine keeps for a channel and puts back with each of its videos: the speed, and whether they show captions.
 * It learns the channel of a video opened from a page only once that plays, and puts back what it has kept right after:
 * what was chosen before then waits here, and is kept in time.
 */
internal class ChannelChoices(private val context: Context) {
    private data class Choices(val videoId: String? = null, val captions: Boolean? = null, val speed: Float? = null)

    private val kept: PlayerData get() = PlayerData.instance(context)
    private var waiting = Choices()

    fun setCaptions(video: EngineVideo?, shown: Boolean) = choose(video) { copy(captions = shown) }

    fun setSpeed(video: EngineVideo?, speed: Float) = choose(video) { copy(speed = speed) }

    /** The engine has another video, or knows more of this one. */
    fun onVideo(video: EngineVideo?) {
        val channel = video?.channelId ?: return
        val chosen = waiting.takeIf { it.videoId == video.videoId } ?: return
        waiting = Choices()
        chosen.speed?.let { kept.setSpeed(channel, it) }
        chosen.captions?.let { shown ->
            // The engine's list takes a channel again and again, and gives it back once at a time.
            while (kept.isSubtitlesPerChannelEnabled(channel)) kept.disableSubtitlesPerChannel(channel)
            if (shown) kept.enableSubtitlesPerChannel(channel)
        }
    }

    private fun choose(video: EngineVideo?, change: Choices.() -> Choices) {
        if (video == null) return
        waiting = (waiting.takeIf { it.videoId == video.videoId } ?: Choices(video.videoId)).change()
        onVideo(video)
    }
}
