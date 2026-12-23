package io.github.andrianleah.cathode.core.model

/** A video as a card shows it. Any text may be empty: the service leaves some out. */
data class Video(
    override val id: String,
    override val title: String,
    val channel: String,
    /** What the card says under the channel: "2.3M views · 4 months ago", "3.4K watching". */
    val details: String,
    val badge: Badge?,
    /** How much has been watched, above 0 and up to 1; null when nothing is known. */
    val watched: Float?,
    override val pictureUrl: String?,
    /** Where it stands in the playlist it was found in, so that the player goes on with the next one. */
    val place: PlaylistPlace? = null,
) : Card

/** The video at [index] of the playlist [id]. */
data class PlaylistPlace(val id: String, val index: Int)

/** What stands in the corner of a video's picture. */
sealed interface Badge {
    data object Live : Badge

    /** The service's own text: a length ("30:10"), "Upcoming", "12 episodes". */
    data class Text(val text: String) : Badge
}

/** A titled row of videos. */
typealias VideoRow = CardRow<Video>

/** More videos of a row. */
typealias VideoPage = CardPage<Video>
