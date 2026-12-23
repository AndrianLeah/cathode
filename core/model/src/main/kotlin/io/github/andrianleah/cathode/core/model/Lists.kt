package io.github.andrianleah.cathode.core.model

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow

/** One of an account's lists of videos. [title] is empty for those that every account has: the pages name them. */
data class VideoList(
    val id: String,
    val kind: Kind,
    val title: String = "",
    val pictureUrl: String? = null,
    /** It has videos you have not seen. */
    val hasNew: Boolean = false,
) {
    enum class Kind { All, Channel, History, WatchLater, Liked, Playlist }
}

/** The channels and lists of who is signed in. No two of one answer have the same id. */
interface Lists {
    /** All, the channels with new videos, then the others by name. */
    suspend fun channels(): List<VideoList>

    /** History, Watch later, the liked ones, then the playlists. */
    suspend fun library(): List<VideoList>

    /** The videos of [list] as one row, or as none when it is empty; like a page of [Feeds] in all else. */
    fun videos(list: VideoList): Flow<List<VideoRow>>

    /** What the player has changed: those lists are no longer as they were read. */
    val outdated: SharedFlow<VideoList.Kind>
}
