package io.github.andrianleah.cathode.core.engine

import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import io.github.andrianleah.cathode.core.model.Badge
import io.github.andrianleah.cathode.core.model.Channel
import io.github.andrianleah.cathode.core.model.PlaylistPlace
import io.github.andrianleah.cathode.core.model.Video

/** What stands between the parts of a second title and of an author: a dot, or in some answers a wide gap. */
private val SEPARATOR = Regex("•|[\\s\u00A0]{3,}")

/** Invisible marks the service wraps names in, to keep their direction in a sentence of another one. */
private val DIRECTION_MARKS = Regex("[\u200E\u200F\u202A-\u202E\u2066-\u2069]")

private fun CharSequence?.parts(): List<String> =
    (this ?: "").replace(DIRECTION_MARKS, "").split(SEPARATOR).map(String::trim).filter(String::isNotEmpty)

/** Who made a video, and what else its second title says: "Channel • 2.3M views • 4 months ago". */
private fun texts(second: CharSequence?, author: String?): Pair<String, String> {
    val texts = second.parts()
    // An episode comes before its channel, and then the author names the latter.
    val channel = author.parts().firstOrNull()?.takeIf { it in texts } ?: texts.firstOrNull().orEmpty()
    return channel to (texts - channel).joinToString(" · ")
}

/** The parts without the handle ("@slowtimber"), which Cathode never shows. */
internal fun CharSequence?.said(): List<String> = parts().filterNot { it.startsWith("@") }

/**
 * The same on the page of [channel]. There the service leaves its name out of its own videos, which have two parts then,
 * and live ones a single part: "371K views • 1 month ago", "99 watching". With one more, the first names somebody.
 */
private fun textsOn(channel: Channel, second: CharSequence?, live: Boolean): Pair<String, String> {
    val said = second.said()
    val isNamed = said.firstOrNull() == channel.title || said.size > if (live) 1 else 2
    return (if (isNamed) said.first() else channel.title) to (if (isNamed) said.drop(1) else said).joinToString(" · ")
}

internal fun MediaItem.picture(): String? = cardImageUrl?.takeIf(String::isNotBlank)

private fun badge(live: Boolean, text: String?): Badge? =
    if (live) Badge.Live else text?.takeIf(String::isNotBlank)?.let(Badge::Text)

private fun watched(live: Boolean, percent: Float): Float? =
    if (live) null else percent.takeIf { it > 0 }?.let { (it / 100f).coerceAtMost(1f) }

/** This item as a video, or null when it is none. */
internal fun MediaItem.toVideo(): Video? = if (type == MediaItem.TYPE_VIDEO) asVideo() else null

/** The same for one whose type the engine does not know, maybe on a channel's [page]. Shorts are hidden in every feed (the design). */
internal fun MediaItem.asVideo(page: Channel? = null): Video? {
    val id = videoId
    if (id.isNullOrBlank() || isShorts) return null
    val (channel, details) = if (page != null) textsOn(page, secondTitle, isLive) else texts(secondTitle, author)
    return Video(
        id = id,
        title = title.orEmpty(),
        channel = channel,
        details = details,
        badge = badge(isLive, badgeText),
        watched = watched(isLive, percentWatched.toFloat()),
        pictureUrl = picture(),
        place = playlistId?.takeIf(String::isNotBlank)?.let { PlaylistPlace(it, playlistIndex) },
    )
}

/** A video as the engine's player keeps it. */
internal typealias EngineVideo = com.liskovsoft.smartyoutubetv2.common.app.models.data.Video

/** This video as one of a row, or null when it is none, or a Short. */
internal fun EngineVideo.toVideo(): Video? =
    if (videoId.isNullOrBlank() || isChapter || isShorts) null else shownAs(title.orEmpty(), secondTitle)

/** This video as the one that plays: [excuse] is what the engine put in place of its title (see [excuseIn]). */
internal fun EngineVideo.playing(excuse: String? = null): Video {
    val known = titleFull.takeUnless { isUnplayable || isUpcoming || it == excuse }
    return shownAs(title?.takeIf(String::isNotBlank) ?: known.orEmpty(), secondTitleFull)
}

/** This video for the engine to open, with what is known of it: the engine finds the rest a few seconds later. */
internal fun Video.toEngine(): EngineVideo = EngineVideo.from(id).also {
    it.title = title
    it.secondTitle = listOf(channel, details).filter(String::isNotEmpty).joinToString(" • ")
    it.cardImageUrl = pictureUrl
    it.isLive = badge == Badge.Live
    it.badge = (badge as? Badge.Text)?.text
    it.percentWatched = watched?.let { part -> part * 100 } ?: NOT_WATCHED
    place?.let { place ->
        it.playlistId = place.id
        it.playlistIndex = place.index
    }
}

/** As the engine has it when the service says nothing. */
private const val NOT_WATCHED = -1f

private fun EngineVideo.shownAs(title: String, second: CharSequence?): Video {
    val (channel, details) = texts(second, getAuthor())
    return Video(
        id = videoId.orEmpty(),
        title = title,
        channel = channel,
        details = details,
        badge = badge(isLive, badge),
        watched = watched(isLive, percentWatched),
        pictureUrl = cardImageUrl?.takeIf(String::isNotBlank),
    )
}
