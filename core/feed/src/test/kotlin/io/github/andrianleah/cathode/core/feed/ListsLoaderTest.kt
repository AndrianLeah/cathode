package io.github.andrianleah.cathode.core.feed

import io.github.andrianleah.cathode.core.model.Video
import io.github.andrianleah.cathode.core.model.VideoList
import io.github.andrianleah.cathode.core.model.VideoList.Kind
import io.github.andrianleah.cathode.core.model.VideoRow
import io.github.andrianleah.cathode.core.testing.FakeConnection
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertSame

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ListsLoaderTest {
    private val history = VideoList("history", Kind.History)
    private val liked = VideoList("liked", Kind.Liked)
    private val fresh = VideoList("fresh", Kind.Channel, "Field Notes", hasNew = true)

    private var source: () -> List<VideoList> = { listOf(history, liked, fresh) }
    private var listsAsked = 0
    private val videosAsked = mutableListOf<String>()
    private val outdated = MutableSharedFlow<Kind>()
    private val connection = FakeConnection()
    private var clock = 0L

    private fun TestScope.loader() = ListsLoader(
        source = { listsAsked++; source() },
        videos = { videosAsked += it.id; flowOf(listOf(VideoRow("", listOf(Video(it.id, "", "", "", null, null, null))))) },
        outdated = outdated,
        connection = connection,
        scope = backgroundScope,
        now = { clock },
    ).also { runCurrent() }

    @Test
    fun `lists without channels stay as they are when you follow or leave one`() = runTest {
        source = { listOf(history, liked) }
        val lists = loader()
        show(lists, liked)

        outdated.emit(Kind.Channel)
        show(lists, liked)

        assertEquals(1, listsAsked)
        assertEquals(listOf("liked"), videosAsked)
    }

    private fun TestScope.show(lists: ListsLoader, vararg shown: VideoList) {
        lists.onShown()
        runCurrent()
        shown.forEach { lists.feed(it).onShown() }
        runCurrent()
    }

    @Test
    fun `it has the lists, and asks for the videos of those that show, once`() = runTest {
        val lists = loader()
        assertEquals(ListsState.Lists(listOf(history, liked, fresh)), lists.state.value)
        assertEquals(emptyList(), videosAsked)

        show(lists, liked)
        show(lists, history, liked)

        assertSame(lists.feed(liked), lists.feed(liked))
        assertEquals(listOf("liked", "history"), videosAsked)
        assertEquals(1, listsAsked)
    }

    @Test
    fun `lists that could not be read are asked for again, by themselves once the connection is back`() = runTest {
        source = { throw IOException("500") }
        val lists = loader()
        assertEquals(ListsState.Error, lists.state.value)

        connection.online.value = false
        lists.reload()
        runCurrent()
        assertEquals(ListsState.Offline, lists.state.value)

        source = { listOf(history) }
        connection.online.value = true
        runCurrent()
        assertEquals(ListsState.Lists(listOf(history)), lists.state.value)
    }

    @Test
    fun `what the player has changed loads again when it next shows, and nothing else does`() = runTest {
        val lists = loader()
        show(lists, history, liked)

        outdated.emit(Kind.History)
        runCurrent()
        assertEquals(listOf("history", "liked"), videosAsked)

        show(lists, history, liked)
        assertEquals(listOf("history", "liked", "history"), videosAsked)
        assertEquals(1, listsAsked)
    }

    @Test
    fun `a channel you follow or leave makes the lists load again when they next show, and so does an hour`() = runTest {
        val all = VideoList("all", Kind.All)
        source = { listOf(all, fresh) }
        val lists = loader()
        show(lists, all)
        outdated.emit(Kind.Channel)
        runCurrent()
        assertEquals(1, listsAsked)

        show(lists, all)
        assertEquals(2, listsAsked)
        assertEquals(listOf("all", "all"), videosAsked)

        clock += 60 * 60 * 1000 + 1
        show(lists, all)
        assertEquals(3, listsAsked)
        assertEquals(3, videosAsked.size)
    }

    @Test
    fun `a list you have seen has nothing new`() = runTest {
        val lists = loader()

        lists.seen(fresh)

        assertEquals(ListsState.Lists(listOf(history, liked, fresh.copy(hasNew = false))), lists.state.value)
    }
}
