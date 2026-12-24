package io.github.andrianleah.cathode.core.engine

import com.liskovsoft.mediaserviceinterfaces.data.MediaItemMetadata
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.BasePlayerController
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.listener.PlayerEventListener
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter

/**
 * Hears of each video that the engine is asked to play, before it opens the player's screen, and what it knows of one
 * beyond its card. The engine tells that to the controllers of its presenter only, in a list that nothing public adds
 * to: hence the reflection, and EngineEarTest, which fails when an engine of another version keeps them elsewhere.
 */
internal class EngineEar(
    private val hear: (MediaItemMetadata) -> Unit,
    private val asked: (EngineVideo) -> Unit = {},
) : BasePlayerController() {
    /** Joining again changes nothing. */
    fun joinTo(presenter: PlaybackPresenter) {
        @Suppress("UNCHECKED_CAST")
        val controllers = LIST.get(presenter) as MutableList<PlayerEventListener>
        if (this !in controllers) controllers += this
    }

    override fun onNewVideo(video: EngineVideo?) {
        video?.let(asked)
    }

    override fun onMetadata(metadata: MediaItemMetadata?) {
        metadata?.let(hear)
    }

    private companion object {
        val LIST = PlaybackPresenter::class.java.getDeclaredField("mEventListeners").apply { isAccessible = true }
    }
}
