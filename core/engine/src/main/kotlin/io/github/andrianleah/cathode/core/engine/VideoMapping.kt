package io.github.andrianleah.cathode.core.engine

import com.liskovsoft.mediaserviceinterfaces.ContentService
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import io.github.andrianleah.cathode.core.model.Badge
import io.github.andrianleah.cathode.core.model.NextPage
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

/** This item as a video, or null when it is none. Shorts are hidden in every feed (the design). */
internal fun MediaItem.toVideo(): Video? {
    val id = videoId
    if (type != MediaItem.TYPE_VIDEO || id.isNullOrBlank() || isShorts) return null
    // "Channel • 2.3M views • 4 months ago"; an episode comes before its channel, and then the author names the latter.
    val texts = secondTitle.parts()
    val channel = author.parts().firstOrNull()?.takeIf { it in texts } ?: texts.firstOrNull().orEmpty()
    return Video(
        id = id,
        title = title.orEmpty(),
        channel = channel,
        details = (texts - channel).joinToString(" · "),
        badge = if (isLive) Badge.Live else badgeText?.takeIf(String::isNotBlank)?.let(Badge::Text),
        watched = if (isLive) null else percentWatched.takeIf { it > 0 }?.let { (it / 100f).coerceAtMost(1f) },
        pictureUrl = cardImageUrl?.takeIf(String::isNotBlank),
    )
}

private fun MediaGroup.videos(): List<Video> = mediaItems.orEmpty().mapNotNull(MediaItem::toVideo)

/** This group as a row, or null when no video is left in it. */
internal fun MediaGroup.toRow(content: ContentService): VideoRow? {
    val videos = videos()
    return if (videos.isEmpty()) null else VideoRow(title.orEmpty(), videos, nextPage(content))
}

/**
 * The engine's plain call, not its observable: at a row's end the call returns null, while the observable ends with
 * the same kind of error as a lost connection.
 */
private fun MediaGroup.nextPage(content: ContentService): NextPage? {
    if (nextPageKey.isNullOrBlank()) return null
    return NextPage {
        withContext(Dispatchers.IO) {
            val group = content.continueGroup(this@nextPage)
            VideoPage(group?.videos().orEmpty(), group?.nextPage(content))
        }
    }
}
