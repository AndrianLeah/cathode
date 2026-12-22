package io.github.andrianleah.cathode.core.engine

import com.liskovsoft.mediaserviceinterfaces.ContentService
import com.liskovsoft.mediaserviceinterfaces.MediaItemService
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemMetadata
import io.github.andrianleah.cathode.core.model.PlaylistPlace
import io.github.andrianleah.cathode.core.model.VideoList
import io.github.andrianleah.cathode.core.model.VideoList.Kind
import io.github.andrianleah.cathode.core.model.VideoRow
import io.reactivex.Observable
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull

class EngineListsTest {
    private val session = FakeSession()

    private fun feeds(content: ContentService) = EngineFeeds({ content }, session)

    private fun feeds(vararg getters: Pair<String, Any?>) = feeds(fake<ContentService>(*getters))

    @Test
    fun `the channels with new videos come after All as the service has them, the others by name`() = runTest {
        val feeds = feeds(
            "getSubscribedChannelsByNewContent" to group(
                null,
                listItem("Zither Hour", key = "z", new = true, picture = "https://service.example/z.jpg"),
                listItem("Bench Test", key = "b", new = true),
                listItem("slow Timber", key = "s"),
                listItem("Nothing to ask for"),
                listItem("Émile's Bread", key = "e"),
                listItem("Field Notes", key = "f"),
            ),
        )

        assertEquals(
            listOf(
                VideoList("all", Kind.All),
                VideoList("z", Kind.Channel, "Zither Hour", "https://service.example/z.jpg", hasNew = true),
                VideoList("b", Kind.Channel, "Bench Test", hasNew = true),
                VideoList("e", Kind.Channel, "Émile's Bread"),
                VideoList("f", Kind.Channel, "Field Notes"),
                VideoList("s", Kind.Channel, "slow Timber"),
            ),
            feeds.channels(),
        )
    }

    @Test
    fun `who follows nobody has All alone, unless the service does not answer at all`() = runTest {
        val nobody = feeds("getSubscribedChannelsByNewContent" to null, "getSubscriptions" to group(null))
        assertEquals(listOf(Kind.All), nobody.channels().map { it.kind })

        val silent = feeds("getSubscribedChannelsByNewContent" to null, "getSubscriptions" to null)
        assertFailsWith<IllegalStateException> { silent.channels() }
    }

    @Test
    fun `the Library has its own three, then every playlist as the service has them`() = runTest {
        val first = group(
            null, listItem("Night skies", channelId = "VLPL1"), listItem("Watch later", channelId = "VLWL"), nextPage = "1",
        )
        val second = group(null, listItem("Liked videos", channelId = "VLLL"), nextPage = "2")
        val third = group(null, listItem("Night skies", channelId = "VLPL2"), listItem("Lost"), nextPage = "3")
        val service = object : ContentService by fake<ContentService>("getPlaylistsObserve" to Observable.just(first)) {
            override fun continueGroup(group: MediaGroup?) = mapOf(first to second, second to third)[group]
        }

        val library = feeds(service).library()

        assertEquals(listOf(Kind.History, Kind.WatchLater, Kind.Liked, Kind.Playlist, Kind.Playlist), library.map { it.kind })
        assertEquals(listOf("VLPL1" to "Night skies", "VLPL2" to "Night skies"), library.drop(3).map { it.id to it.title })
        assertEquals(library.size, library.distinctBy { it.id }.size)
    }

    @Test
    fun `the service sends the last playlists again and again, always with a page to come, and is asked once`() = runTest {
        var asked = 0
        fun page() = group(null, listItem("Night skies", channelId = "VLPL1"), nextPage = "${asked++}")
        val service = object : ContentService by fake<ContentService>("getPlaylistsObserve" to Observable.just(page())) {
            override fun continueGroup(group: MediaGroup?) = page()
        }

        assertEquals("VLPL1", feeds(service).library().last().id)
        assertEquals(2, asked)
    }

    @Test
    fun `lists that cannot be read, or are answered as to nobody, are an error`() = runTest {
        val offline = feeds("getPlaylistsObserve" to Observable.error<MediaGroup>(IOException("offline")))
        assertEquals("offline", assertFailsWith<IOException> { offline.library() }.message)

        session.overlooked = true
        assertFailsWith<IllegalStateException> { feeds("getSubscribedChannelsByNewContent" to group(null)).channels() }
    }

    /** What the engine is asked for, and with what: each answers with one video of that name. */
    private val service = object : ContentService by fake<ContentService>() {
        private fun one(name: String) = group("Title", item(name), item("short", shorts = true))
        override fun getSubscriptionsObserve(): Observable<MediaGroup> = Observable.just(one("all"))
        override fun getHistoryObserve(): Observable<MediaGroup> = Observable.just(one("history"))
        override fun getGroupObserve(key: String?): Observable<MediaGroup> = Observable.just(one("group $key"))
        override fun getChannelObserve(id: String?): Observable<List<MediaGroup>> =
            Observable.just(listOf(group("Nothing"), one("channel $id"), one("other")))
    }

    @Test
    fun `each list's videos are asked for in its own way, and are one row`() = runTest {
        val wanted = mapOf(
            VideoList("all", Kind.All) to "all",
            VideoList("key", Kind.Channel) to "group key",
            VideoList("history", Kind.History) to "history",
            VideoList("VLWL", Kind.WatchLater) to "channel VLWL",
            VideoList("VLLL", Kind.Liked) to "channel VLLL",
            VideoList("VLPL1", Kind.Playlist) to "channel VLPL1",
        )

        assertEquals(
            wanted.values.map { listOf(listOf(listOf(it))) },
            wanted.keys.map { list -> feeds(service).videos(list).toList().map { rows -> rows.map { row -> row.videos.map { it.id } } } },
        )
        // The column names them already.
        assertEquals("", feeds(service).videos(VideoList("history", Kind.History)).toList().single().single().title)
    }

    @Test
    fun `a mix, which the service makes as it plays, has the videos that would play`() = runTest {
        val playing = object : MediaItemService by fake<MediaItemService>() {
            override fun getMetadataObserve(videoId: String?, playlistId: String?, index: Int, params: String?): Observable<MediaItemMetadata> {
                val others = group("More like this", item("other"))
                val mix = group("Mix", item("first", playlist = playlistId, index = 0), item("second", playlist = playlistId, index = 1))
                return Observable.just(fake("getSuggestions" to listOf(others, mix)))
            }
        }
        val feeds = EngineFeeds({ service }, session) { playing }

        val row = feeds.videos(VideoList("VLRDabc", Kind.Playlist)).toList().single().single()

        assertEquals("", row.title)
        assertEquals(listOf("first" to PlaylistPlace("RDabc", 0), "second" to PlaylistPlace("RDabc", 1)), row.videos.map { it.id to it.place })
    }

    @Test
    fun `a list that begins with pages of Shorts alone begins with the first video after them`() = runTest {
        val shorts = List(3) { group(null, item("short $it", shorts = true), nextPage = "$it") }
        val service = object : ContentService by fake<ContentService>("getHistoryObserve" to Observable.just(shorts[0])) {
            override fun continueGroup(group: MediaGroup?) =
                shorts.getOrNull(shorts.indexOf(group) + 1) ?: group(null, item("a"), nextPage = "more")
        }

        val row = feeds(service).videos(VideoList("history", Kind.History)).toList().single().single()

        assertEquals(listOf("a"), row.videos.map { it.id })
        assertNotNull(row.next)
    }

    @Test
    fun `a list of nothing but Shorts is not read for ever`() = runTest {
        var asked = 0
        fun page() = group(null, item("short", shorts = true), nextPage = "${asked++}")
        val service = object : ContentService by fake<ContentService>("getHistoryObserve" to Observable.just(page())) {
            override fun continueGroup(group: MediaGroup?) = page()
        }

        assertEquals(listOf(emptyList<VideoRow>()), feeds(service).videos(VideoList("history", Kind.History)).toList())
        assertEquals(10, asked)
    }

    @Test
    fun `a list without videos is one empty page`() = runTest {
        val feeds = feeds("getHistoryObserve" to Observable.just(group(null)))

        assertEquals(listOf(emptyList<VideoRow>()), feeds.videos(VideoList("history", Kind.History)).toList())
    }
}
