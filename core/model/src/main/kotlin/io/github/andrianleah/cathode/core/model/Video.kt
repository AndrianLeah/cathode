package io.github.andrianleah.cathode.core.model

/** A video as a card shows it. Any text may be empty: the service leaves some out. */
data class Video(
    val id: String,
    val title: String,
    val channel: String,
    /** What the card says under the channel: "2.3M views · 4 months ago", "3.4K watching". */
    val details: String,
    val badge: Badge?,
    /** How much has been watched, above 0 and up to 1; null when nothing is known. */
    val watched: Float?,
    val pictureUrl: String?,
    /** Where it stands in the playlist it was found in, so that the player goes on with the next one. */
    val place: PlaylistPlace? = null,
)

/** The video at [index] of the playlist [id]. */
data class PlaylistPlace(val id: String, val index: Int)

/** What stands in the corner of a video's picture. */
sealed interface Badge {
    data object Live : Badge

    /** The service's own text: a length ("30:10"), "Upcoming", "12 episodes". */
    data class Text(val text: String) : Badge
}

/** A titled row of videos; [next] is null when the service has no more of them. Titles and videos may repeat on a page. */
data class VideoRow(val title: String, val videos: List<Video>, val next: NextPage? = null)

/** More videos of a row, and where to ask for those after them. A page may be empty and still have a next one. */
data class VideoPage(val videos: List<Video>, val next: NextPage?)

/** The rest of a row, read when asked for. */
fun interface NextPage {
    /** Fails with the engine's error when the page cannot be read. */
    suspend fun load(): VideoPage
}

/** This row, longer by [page]. The videos it already has are left out, and those it shows keep their places. */
operator fun VideoRow.plus(page: VideoPage): VideoRow {
    val known = videos.mapTo(mutableSetOf()) { it.id }
    return copy(videos = videos + page.videos.filter { known.add(it.id) }, next = page.next)
}
