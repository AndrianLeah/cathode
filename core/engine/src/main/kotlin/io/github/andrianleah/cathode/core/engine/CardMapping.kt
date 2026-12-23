package io.github.andrianleah.cathode.core.engine

import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import io.github.andrianleah.cathode.core.model.Card
import io.github.andrianleah.cathode.core.model.CardPage
import io.github.andrianleah.cathode.core.model.CardRow
import io.github.andrianleah.cathode.core.model.Channel
import io.github.andrianleah.cathode.core.model.NextPage
import io.github.andrianleah.cathode.core.model.Playlist
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** How the ids of playlists and of channels begin: the engine has both in the place of a channel's. */
private const val PLAYLIST = "VL"
private const val CHANNEL = "UC"

/**
 * This item as a card, or null when it is none. It is known by its ids: what the service finds has no type. On the [page]
 * of a channel, what does not say whose it is is that channel's, and the channel itself is only a tab of the page.
 */
internal fun MediaItem.toCard(page: Channel? = null): Card? {
    val id = channelId.orEmpty()
    return when {
        id.startsWith(PLAYLIST) -> toPlaylist(id, page)
        !videoId.isNullOrBlank() -> asVideo(page)
        id.startsWith(CHANNEL) && id != page?.id -> toChannel(id)
        else -> null
    }
}

private fun MediaItem.name(): String? = title?.takeIf(String::isNotBlank)

/** "@slowtimber • 412K subscribers". */
private fun MediaItem.toChannel(id: String): Channel? = name()?.let { Channel(id, it, secondTitle.said().lastOrNull().orEmpty(), picture()) }

/** "Slow Timber" with "17 videos" on the picture; on a channel's page "4.7K views"; of an album "Room Tone • Album • 21 songs". */
private fun MediaItem.toPlaylist(id: String, page: Channel?): Playlist? = name()?.let {
    val said = secondTitle.said()
    val count = badgeText?.takeIf(String::isNotBlank) ?: said.getOrNull(2)
    Playlist(id, it, by = if (page != null && said.size < 3) page.title else said.firstOrNull().orEmpty(), count, picture())
}

/**
 * How the engine's groups become rows: what [card] makes of their items, without those it makes nothing of, and [more] of
 * a group when a row is asked for it.
 */
internal class Rows<T : Card>(private val more: (MediaGroup) -> MediaGroup?, private val card: (MediaItem) -> T?) {
    /** [group] as a row, from the first of its [pages] with a card in it, or null when none has one. */
    tailrec fun row(group: MediaGroup, pages: Int = 1): CardRow<T>? {
        val cards = cards(group)
        if (cards.isNotEmpty()) return CardRow(group.title.orEmpty(), cards, next(group))
        if (pages <= 1 || group.nextPageKey.isNullOrBlank()) return null
        return row(more(group) ?: return null, pages - 1)
    }

    private fun cards(group: MediaGroup): List<T> = group.mediaItems.orEmpty().mapNotNull(card)

    private fun next(group: MediaGroup): NextPage<T>? = if (group.nextPageKey.isNullOrBlank()) null else NextPage {
        withContext(Dispatchers.IO) {
            val page = more(group)
            CardPage(page?.let(::cards).orEmpty(), page?.let(::next))
        }
    }
}
