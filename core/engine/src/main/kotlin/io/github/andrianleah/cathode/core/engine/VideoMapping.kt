package io.github.andrianleah.cathode.core.engine

import com.liskovsoft.mediaserviceinterfaces.ContentService
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import io.github.andrianleah.cathode.core.model.Badge
import io.github.andrianleah.cathode.core.model.NextPage
import io.github.andrianleah.cathode.core.model.PlaylistPlace
import io.github.andrianleah.cathode.core.model.Video
import io.github.andrianleah.cathode.core.model.VideoPage
import io.github.andrianleah.cathode.core.model.VideoRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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

private fun badge(live: Boolean, text: String?): Badge? =
    if (live) Badge.Live else text?.takeIf(String::isNotBlank)?.let(Badge::Text)

private fun watched(live: Boolean, percent: Float): Float? =
    if (live) null else percent.takeIf { it > 0 }?.let { (it / 100f).coerceAtMost(1f) }

/** This item as a video, or null when it is none. Shorts are hidden in every feed (the design). */
internal fun MediaItem.toVideo(): Video? {
    val id = videoId
    if (type != MediaItem.TYPE_VIDEO || id.isNullOrBlank() || isShorts) return null
    val (channel, details) = texts(secondTitle, author)
    return Video(
        id = id,
        title = title.orEmpty(),
        channel = channel,
        details = details,
        badge = badge(isLive, badgeText),
        watched = watched(isLive, percentWatched.toFloat()),
        pictureUrl = cardImageUrl?.takeIf(String::isNotBlank),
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

private fun MediaGroup.videos(): List<Video> = mediaItems.orEmpty().mapNotNull(MediaItem::toVideo)

/** This group as a row, from the first of its [pages] with a video in it, or null when none has one: Shorts are left out. */
internal tailrec fun MediaGroup.toRow(content: ContentService, pages: Int = 1): VideoRow? {
    val videos = videos()
    if (videos.isNotEmpty()) return VideoRow(title.orEmpty(), videos, nextPage(content))
    if (pages <= 1 || nextPageKey.isNullOrBlank()) return null
    return (content.continueGroup(this) ?: return null).toRow(content, pages - 1)
}

/**
 * The engine's plain call, not its observable: at a row's end the call returns null, while the observable ends with
 * the same kind of error as a lost connection.
 */
private fun MediaGroup.nextPage(content: ContentService): NextPage<Video>? {
    if (nextPageKey.isNullOrBlank()) return null
    return NextPage {
        withContext(Dispatchers.IO) {
            val group = content.continueGroup(this@nextPage)
            VideoPage(group?.videos().orEmpty(), group?.nextPage(content))
        }
    }
}
