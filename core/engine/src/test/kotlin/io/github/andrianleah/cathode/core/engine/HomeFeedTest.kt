package io.github.andrianleah.cathode.core.engine

import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import io.reactivex.Observable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class HomeFeedTest {
    private fun feedOf(home: Observable<List<MediaGroup>>) = HomeFeed { contentService(home) }

    @Test
    fun `rows maps groups to rows`() = runTest {
        val home = Observable.just(
            listOf(
                group(
                    "Recommended",
                    item("aaaaaaaaaaa", "First", "Channel A"),
                    item("bbbbbbbbbbb", "Second", "Channel B", live = true),
                ),
            ),
        )

        val rows = feedOf(home).rows().first()

        assertEquals(
            listOf(
                FeedRow(
                    "Recommended",
                    listOf(
                        FeedVideo("aaaaaaaaaaa", "First", "Channel A", false),
                        FeedVideo("bbbbbbbbbbb", "Second", "Channel B", true),
                    ),
                ),
            ),
            rows,
        )
    }

    @Test
    fun `rows drops shorts, channels and items without a video id`() = runTest {
        val home = Observable.just(
            listOf(
                group(
                    "Mixed",
                    item("sssssssssss", "A Short", shorts = true),
                    item(null, "A channel", type = MediaItem.TYPE_CHANNEL),
                    item(" ", "No id"),
                    item("vvvvvvvvvvv", "A video", "Channel V"),
                ),
            ),
        )

        val rows = feedOf(home).rows().first()

        assertEquals(listOf(FeedRow("Mixed", listOf(FeedVideo("vvvvvvvvvvv", "A video", "Channel V", false)))), rows)
    }

    @Test
    fun `rows drops a group left with no videos`() = runTest {
        val home = Observable.just(
            listOf(
                group("Shorts", item("sssssssssss", shorts = true)),
                group("Recommended", item("aaaaaaaaaaa", "First", "Channel A")),
            ),
        )

        val rows = feedOf(home).rows().first()

        assertEquals(listOf("Recommended"), rows.map { it.title })
    }

    @Test
    fun `rows adds each part the engine sends to the rows before it`() = runTest {
        // The engine sends Home in parts: a list per page, or per section it had to fetch on its own.
        val home = Observable.just(
            listOf(group("Recommended", item("aaaaaaaaaaa", "First", "Channel A"))),
            listOf(group("Music", item("mmmmmmmmmmm", "Song", "Channel M"))),
        )

        val emissions = feedOf(home).rows().toList()

        assertEquals(listOf(listOf("Recommended"), listOf("Recommended", "Music")), emissions.map { rows -> rows.map { it.title } })
    }

    @Test
    fun `rows emits an empty home when the engine sends nothing`() = runTest {
        // The service sometimes sends a visitor who is not signed in a Home of empty sections: the engine then
        // completes without a single list.
        val rows = feedOf(Observable.empty()).rows().first()

        assertEquals(emptyList(), rows)
    }

    @Test
    fun `music reads the engine's music section`() = runTest {
        // The smoke run's check when the service sends an empty Home: Music has rows for a visitor who is not signed
        // in.
        val content = contentService(
            home = Observable.empty(),
            music = Observable.just(listOf(group("Top music videos", item("mmmmmmmmmmm", "Song", "Channel M")))),
        )

        val rows = HomeFeed.music { content }.rows().first()

        assertEquals(listOf(FeedRow("Top music videos", listOf(FeedVideo("mmmmmmmmmmm", "Song", "Channel M", false)))), rows)
    }

    @Test
    fun `rows surfaces engine errors`() = runTest {
        val feed = feedOf(Observable.error(IOException("offline")))

        val error = assertFailsWith<IOException> { feed.rows().first() }

        assertEquals("offline", error.message)
    }
}
