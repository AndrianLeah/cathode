package io.github.andrianleah.cathode.core.engine

import com.liskovsoft.smartyoutubetv2.common.app.models.playback.listener.PlayerEventListener

/**
 * Stands between the player and the [engine], which goes on to the next video as soon as it hears that this one is over:
 * while [held], it does not hear it. Let go, it does, if the video is still at its end ([ended]). SmartTube itself waits
 * in the same way while one of its dialogs is open.
 */
internal class HeldEnd(private val engine: PlayerEventListener, private val ended: () -> Boolean) : PlayerEventListener by engine {
    private var isWaiting = false

    var held = false
        set(value) {
            field = value
            if (value || !isWaiting) return
            isWaiting = false
            if (ended()) engine.onPlayEnd()
        }

    override fun onPlayEnd() {
        if (held) isWaiting = true else engine.onPlayEnd()
    }

    /** The video that is over is no longer there. */
    fun forget() {
        isWaiting = false
    }
}
