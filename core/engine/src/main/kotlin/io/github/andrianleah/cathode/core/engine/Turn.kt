package io.github.andrianleah.cathode.core.engine

/**
 * Which one of several owners may act now: the newest to [take] it. Used for the player screens: the engine has one
 * PlaybackPresenter, and an old screen's late onStop or onDestroy (Back, then another video at once) would otherwise
 * release or close the new screen's video. Main thread only.
 */
internal class Turn<T : Any> {
    var holder: T? = null
        private set

    fun take(owner: T) {
        holder = owner
    }

    fun isHeldBy(owner: T): Boolean = holder === owner

    fun leave(owner: T) {
        if (holder === owner) holder = null
    }
}
