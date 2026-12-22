package io.github.andrianleah.cathode.core.engine

import com.liskovsoft.mediaserviceinterfaces.ContentService
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import io.github.andrianleah.cathode.core.model.VideoRow
import io.reactivex.Observable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class EngineFeedsTest {
    private fun home(parts: Observable<List<MediaGroup>>) = EngineFeeds { fake("getHomeObserve" to parts) }.home()
    private fun live(parts: Observable<List<MediaGroup>>) = EngineFeeds { fake("getLiveObserve" to parts) }.live()

    /** Home and Live are read the same way: each case holds for both. */
    private fun bothFeeds(
        parts: () -> Observable<List<MediaGroup>>,
        check: suspend (Flow<List<VideoRow>>) -> Unit,
    ) = runTest {
        check(home(parts()))
        check(live(parts()))
    }

    private fun part(vararg groups: MediaGroup): List<MediaGroup> = groups.toList()
    private fun List<VideoRow>.ids() = map { row -> row.title to row.videos.map { it.id } }

    @Test
    fun `rows keep the engine's order and leave out what is not a video`() = bothFeeds(
        parts = {
            Observable.just(
                part(
                    group("Recommended", item("a"), item("s", shorts = true), item(null), item("b", live = true)),
                    group("Shorts", item("s", shorts = true)),
                    group("Nothing"),
                    group(null, item("c")),
                ),
            )
        },
        check = { feed -> assertEquals(listOf("Recommended" to listOf("a", "b"), "" to listOf("c")), feed.first().ids()) },
    )

    @Test
    fun `two groups of one title stay two rows, and a video in both is in both`() = bothFeeds(
        parts = { Observable.just(part(group("Snow and more", item("a")), group("Snow and more", item("a"), item("b")))) },
        check = { feed ->
            assertEquals(
                listOf("Snow and more" to listOf("a"), "Snow and more" to listOf("a", "b")),
                feed.first().ids(),
            )
        },
    )

    @Test
    fun `each part the engine sends is added to the rows before it`() = bothFeeds(
        parts = { Observable.just(part(group("One", item("a"))), part(group("Two", item("b")))) },
        check = { feed ->
            assertEquals(listOf(listOf("One"), listOf("One", "Two")), feed.toList().map { rows -> rows.map { it.title } })
        },
    )

    @Test
    fun `an engine that sends nothing gives one empty page`() = bothFeeds(
        // The service sometimes sends a visitor who is not signed in a Home of empty sections: the engine then
        // completes without a single list.
        parts = { Observable.empty() },
        check = { feed -> assertEquals(listOf(emptyList<VideoRow>()), feed.toList()) },
    )

    @Test
    fun `an engine error ends the feed with it`() = bothFeeds(
        parts = { Observable.error(IOException("offline")) },
        check = { feed -> assertEquals("offline", assertFailsWith<IOException> { feed.first() }.message) },
    )

    /** Home with one row, whose next pages are [pages] in order, then none. */
    private suspend fun rowWithPages(first: MediaGroup, vararg pages: Pair<MediaGroup, MediaGroup?>): VideoRow {
        val service = object : ContentService by fake<ContentService>("getHomeObserve" to Observable.just(listOf(first))) {
            override fun continueGroup(mediaGroup: MediaGroup?): MediaGroup? = pages.single { it.first === mediaGroup }.second
        }
        return EngineFeeds { service }.home().first().single()
    }

    @Test
    fun `a row's next page is the engine's next group, with its own next page`() = runTest {
        val first = group("Row", item("a"), nextPage = "1")
        val second = group("Row", item("b"), item("s", shorts = true), nextPage = "2")
        val third = group("Row", item("c"))
        val row = rowWithPages(first, first to second, second to third)

        val page = assertNotNull(row.next).load()
        assertEquals(listOf("b"), page.videos.map { it.id })
        val last = assertNotNull(page.next).load()
        assertEquals(listOf("c"), last.videos.map { it.id })
        assertNull(last.next)
    }

    @Test
    fun `a row without a next page key has no next page`() = runTest {
        assertNull(rowWithPages(group("Row", item("a"))).next)
        assertNull(rowWithPages(group("Row", item("a"), nextPage = "")).next)
    }

    @Test
    fun `a row whose engine group has no more ends with an empty page`() = runTest {
        val first = group("Row", item("a"), nextPage = "1")

        val page = assertNotNull(rowWithPages(first, first to null).next).load()

        assertEquals(emptyList(), page.videos)
        assertNull(page.next)
    }

    @Test
    fun `a next page that cannot be read says so`() = runTest {
        val first = group("Row", item("a"), nextPage = "1")
        val service = object : ContentService by fake<ContentService>("getHomeObserve" to Observable.just(listOf(first))) {
            override fun continueGroup(mediaGroup: MediaGroup?): MediaGroup = throw IllegalStateException("offline")
        }
        val next = assertNotNull(EngineFeeds { service }.home().first().single().next)

        assertEquals("offline", assertFailsWith<IllegalStateException> { next.load() }.message)
    }
}
