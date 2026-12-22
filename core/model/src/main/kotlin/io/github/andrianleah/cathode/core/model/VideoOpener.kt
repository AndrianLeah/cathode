package io.github.andrianleah.cathode.core.model

/** Plays a video, in the player's own screen. */
fun interface VideoOpener {
    fun open(video: Video)
}
