package io.github.andrianleah.cathode.core.model

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** What plays, and what can be asked of it. Called and read on the main thread. */
interface Player {
    val state: StateFlow<PlayerState>

    /** Twice a second, and at once after a seek. */
    val progress: StateFlow<Progress>

    /** What is said now, a line break between two; empty when nothing is. */
    val caption: StateFlow<String>

    fun play()
    fun pause()

    /** Loads the video once more, from where it was: by itself it may have stopped trying. */
    fun tryAgain()
    fun seekTo(positionMs: Long)

    /** The start of this video, or the video before it when this one has just begun. */
    fun previous()
    fun next()

    /** Plays one of [PlayerState.upNext]'s videos. */
    fun open(video: Video)

    /** Says whether Up next is open: its row is not replaced while it is, even when the video changes. */
    fun browsing(upNext: Boolean)

    /** Null is Auto. */
    fun setQuality(height: Int?)
    fun setSpeed(speed: Float)
    fun setAudio(track: Track)

    /** Null is Off. */
    fun setCaptions(track: Track?)

    /** Subscribes to the channel of the video, or no longer; without [PlayerState.yours] it does nothing, as [setOpinion]. */
    fun setSubscribed(subscribed: Boolean)
    fun setOpinion(opinion: Opinion)

    /** Your playlists, Watch later first, again at each change; it fails when they cannot be read. Only with [PlayerState.yours]. */
    fun playlists(): Flow<List<PlaylistChoice>>

    /** Puts the video in one of [playlists], or takes it out. It shows at once; what the service does not take goes back. */
    fun setSaved(playlist: PlaylistChoice, saved: Boolean)

    /** Says whether something is read beside the video: until it no longer is, the video that follows waits. */
    fun reading(beside: Boolean)

    /** The small picture of that moment, or null when the video has none. */
    suspend fun preview(positionMs: Long): Preview?
}

/** All that is known of the video; what is not known yet is empty. */
data class PlayerState(
    val video: Video? = null,
    val phase: Phase = Phase.Loading,
    val live: Boolean = false,
    /** The picture's width over its height. */
    val aspect: Float = 16f / 9f,
    /** Whether the video has shown one: until then, where it goes there is still the last one of the video before. */
    val hasPicture: Boolean = false,
    /** Two or more, from the first; or none. */
    val chapters: List<Chapter> = emptyList(),
    /** From the first; two of a kind never overlap. */
    val segments: List<Segment> = emptyList(),
    val upNext: VideoRow? = null,
    val quality: Quality = Quality(),
    val speed: Float = 1f,
    val audio: Tracks = Tracks(),
    val captions: Tracks = Tracks(),
    /** Null with nobody signed in, or until it is known. */
    val yours: YourSide? = null,
    /** Whether the video is in one of your playlists, as far as is known. */
    val saved: Boolean = false,
    /** Null until the service has said it. */
    val about: About? = null,
)

/** How whoever is signed in stands with a video: whether they subscribe to its channel, and what they think of it. */
data class YourSide(val subscribed: Boolean, val opinion: Opinion)

/** One of your playlists, and whether it [has] the video. */
data class PlaylistChoice(val id: String, val title: String, val has: Boolean)

enum class Opinion { None, Liked, Disliked }

sealed interface Phase {
    /** Nothing moves yet: the video opens, waits for the network, or is being mended. */
    data object Loading : Phase
    data object Playing : Phase
    data object Paused : Phase

    /** A premiere or a live stream that has not begun; [reason] says when, in the service's words. */
    data class Upcoming(val reason: String) : Phase

    /** The video cannot play; [reason] says why, in the service's words. */
    data class Failed(val reason: String) : Phase
}

/** Where the video is; a [durationMs] of 0 is not known yet. */
data class Progress(val positionMs: Long = 0, val durationMs: Long = 0, val bufferedMs: Long = 0)

data class Chapter(val title: String, val startMs: Long, val pictureUrl: String?)

/** The heights a video can play in: [auto] is what Auto plays, [heights] the lower ones, [chosen] null while on Auto. */
data class Quality(val auto: Int? = null, val heights: List<Int> = emptyList(), val chosen: Int? = null)

/** A language to hear or to read; [automatic] when a machine spoke, wrote or translated it. */
data class Track(val id: String, val name: String, val automatic: Boolean = false)

data class Tracks(val all: List<Track> = emptyList(), val chosen: Track? = null)

/** One of the small pictures on a sheet of [columns] by [rows], counted from 0. */
data class Preview(val sheetUrl: String, val column: Int, val row: Int, val columns: Int, val rows: Int)
