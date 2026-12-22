package io.github.andrianleah.cathode.core.engine

import android.content.Context
import io.github.andrianleah.cathode.core.model.Video
import io.github.andrianleah.cathode.core.model.VideoOpener

/** Opens videos in the player screen registered with [EngineSetup.install]. */
class EngineOpener(context: Context) : VideoOpener {
    // The engine starts the player in a task of its own, so any context will do, and this one leaks no screen.
    private val context = context.applicationContext

    override fun open(video: Video) = EnginePlayback.open(context, video.id)
}
