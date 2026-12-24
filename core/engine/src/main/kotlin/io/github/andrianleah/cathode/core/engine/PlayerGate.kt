package io.github.andrianleah.cathode.core.engine

/**
 * Whether the engine may open the player's screen. For a cast it opens it twice in a row, and once more five seconds
 * later whatever has happened since: a player that you had left would come back, over another app too.
 */
internal class PlayerGate {
    /** How the engine is let, or kept from it: [EngineSetup] knows the screen. */
    var allow: (Boolean) -> Unit = {}
    private var open = false
    private var commanded = false
    private var video: EngineVideo? = null

    /** Whether there is a player, or one is to come. */
    val hasVideo: Boolean get() = video != null

    /** Whether the last video was asked for by a phone. */
    var byPhone = false
        private set

    fun onAsked(video: EngineVideo) {
        this.video = video
        byPhone = commanded
        set(true)
    }

    fun onShown() = set(true)

    /** [forGood]: it is closing, and not behind another app. */
    fun onLeft(forGood: Boolean) {
        if (forGood) video = null
        set(false)
    }

    /** What a phone wants of a player that is behind brings it to the front. */
    fun onCommand() {
        commanded = true
        allow(hasVideo)
    }

    fun onCommandDone() {
        commanded = false
        allow(open)
    }

    private fun set(open: Boolean) {
        this.open = open
        allow(open)
    }
}
