package io.github.andrianleah.cathode.core.engine

import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup
import io.github.andrianleah.cathode.core.model.Chapter
import io.github.andrianleah.cathode.core.model.NextPage
import io.github.andrianleah.cathode.core.model.Video
import io.github.andrianleah.cathode.core.model.VideoPage
import io.github.andrianleah.cathode.core.model.VideoRow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The rows the engine gives its player's screen, in its order: the chapters, the playlist, what it suggests. They are
 * held as the engine's own, since a video knows its row only while something holds it, and by that row the engine finds
 * what comes next. [askMore] gets a row's last video when its end is reached, as the engine's screen tells it.
 */
internal class Suggestions(private val askMore: (EngineVideo) -> Unit) {
    private val rows = mutableListOf<VideoGroup>()

    /** Grows with every change, for who waits for one. */
    private val changes = MutableStateFlow(0)

    /** The videos of the last row given, by id: that row can still be on the screen when the engine has other ones. */
    private val given = mutableMapOf<String, EngineVideo>()

    val isEmpty: Boolean get() = rows.isEmpty()

    /** In order; one alone is the whole video, so none. */
    val chapters: List<Chapter>
        get() = rows.firstOrNull { it.isChapters }?.videos.orEmpty()
            .map { Chapter(it.title.orEmpty(), it.startTimeMs, it.cardImageUrl?.takeIf(String::isNotBlank)) }
            .sortedBy { it.startMs }
            .takeIf { it.size > 1 }
            .orEmpty()

    /** A new row, or one of these again: the engine makes a row grow and gives the same one. */
    fun update(group: VideoGroup?) {
        // A sync only says how much of a video was watched, elsewhere.
        if (group == null || group.isEmpty || group.action == VideoGroup.ACTION_SYNC) return
        val at = indexOf(group)
        when {
            at >= 0 -> rows[at] = group
            group.position in rows.indices -> rows.add(group.position, group)
            else -> rows += group
        }
        changed()
    }

    fun remove(group: VideoGroup?) {
        val at = indexOf(group)
        if (at < 0) return
        val left = rows[at].videos - group!!.videos.toSet()
        if (left.isEmpty()) rows.removeAt(at) else rows[at] = VideoGroup.from(left)
        changed()
    }

    fun clear() {
        rows.clear()
        changed()
    }

    fun indexOf(group: VideoGroup?): Int = rows.indexOfFirst { it.id == group?.id }

    fun at(index: Int): VideoGroup? = rows.getOrNull(index)

    /** The engine's own video of the last row given. */
    fun find(id: String): EngineVideo? = given[id]

    /** The first row with a video after the one that [playing]s; of a playlist, what comes after it. */
    fun upNext(playing: String?): VideoRow? {
        rows.filterNot { it.isChapters }.forEach { row ->
            val start = row.videos.indexOfFirst { it.videoId == playing } + 1
            val videos = give(row.videos.drop(start), first = true)
            if (videos.isNotEmpty()) return VideoRow(row.title.orEmpty(), videos, row.next())
        }
        return null
    }

    private fun give(videos: List<EngineVideo>, first: Boolean): List<Video> {
        if (first) given.clear()
        return videos.mapNotNull { video -> video.toVideo()?.also { given[it.id] = video } }
    }

    private fun VideoGroup.next(): NextPage<Video>? = if (nextPageKey.isNullOrBlank()) null else More(id, videos.size)

    private fun changed() = changes.update { it + 1 }

    /** What a row holds after its first [known] videos. */
    private inner class More(private val id: Int, private val known: Int) : NextPage<Video> {
        private val row: VideoGroup? get() = rows.firstOrNull { it.id == id }

        override suspend fun load(): VideoPage {
            val last = row?.videos?.lastOrNull()
            if (last != null && row?.videos?.size == known) {
                askMore(last)
                // At an error the engine says nothing.
                withTimeoutOrNull(MORE_TIMEOUT_MS) { changes.first { row?.videos?.size != known } }
            }
            val now = row ?: return VideoPage(emptyList(), null)
            return VideoPage(give(now.videos.drop(known), first = false), now.next())
        }
    }

    private companion object {
        const val MORE_TIMEOUT_MS = 10_000L
    }
}
