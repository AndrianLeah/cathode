package io.github.andrianleah.cathode.core.feed

import io.github.andrianleah.cathode.core.model.NextPage
import io.github.andrianleah.cathode.core.model.Video
import io.github.andrianleah.cathode.core.model.VideoPage
import io.github.andrianleah.cathode.core.model.VideoRow
import io.github.andrianleah.cathode.core.testing.FakeConnection
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.consumeAsFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class FeedLoaderTest {
    /** Each load of the page gets a channel of its own: what the service sends, until it is closed. */
    private val loads = mutableListOf<Channel<List<VideoRow>>>()
    private val connection = FakeConnection()
    private var clock = 0L

    private fun TestScope.loader() = FeedLoader(
        source = { Channel<List<VideoRow>>(Channel.UNLIMITED).also { loads += it }.consumeAsFlow() },
        connection = connection,
        scope = backgroundScope,
        now = { clock },
    ).also { runCurrent() }

    private fun TestScope.send(vararg rows: VideoRow, load: Int = loads.lastIndex) {
        loads[load].trySend(rows.toList())
        runCurrent()
    }

    private fun TestScope.end(error: Throwable? = null) {
        loads.last().close(error)
        runCurrent()
    }

    private fun video(id: String) = Video(id, id, "", "", null, null, null)

    private fun row(title: String, vararg ids: String, next: NextPage<Video>? = null) = VideoRow(title, ids.map(::video), next)

    private fun page(vararg ids: String, next: NextPage<Video>? = null) = VideoPage(ids.map(::video), next)

    private fun FeedLoader<Video>.ids(row: Int = 0) = (state.value as FeedState.Rows<Video>).rows[row].cards.map { it.id }

    @Test
    fun `it waits until the first rows, then shows each part`() = runTest {
        val loader = loader()
        assertEquals(FeedState.Loading, loader.state.value)

        send(row("a", "1"))
        assertEquals(FeedState.Rows(listOf(row("a", "1"))), loader.state.value)
        send(row("a", "1"), row("b", "2"))
        assertEquals(FeedState.Rows(listOf(row("a", "1"), row("b", "2"))), loader.state.value)
    }

    @Test
    fun `a page without a row is empty, unless it could not be read or there is no connection`() = runTest {
        val loader = loader()
        send()
        end()
        assertEquals(FeedState.Empty, loader.state.value)

        loader.reload()
        runCurrent()
        end(IOException("timeout"))
        assertEquals(FeedState.Error, loader.state.value)

        connection.online.value = false
        loader.reload()
        runCurrent()
        end(IOException("no network"))
        assertEquals(FeedState.Offline, loader.state.value)
    }

    @Test
    fun `an error after some rows keeps them`() = runTest {
        val loader = loader()
        send(row("a", "1"))
        end(IOException("reset"))

        assertEquals(listOf("1"), loader.ids())
    }

    @Test
    fun `it loads again by itself when the connection is back, but not after an error`() = runTest {
        connection.online.value = false
        val loader = loader()
        end(IOException("no network"))
        connection.online.value = true
        runCurrent()
        assertEquals(2, loads.size)
        assertEquals(FeedState.Loading, loader.state.value)

        end(IOException("500"))
        connection.online.value = false
        runCurrent()
        connection.online.value = true
        runCurrent()
        assertEquals(2, loads.size)
        assertEquals(FeedState.Error, loader.state.value)
    }

    @Test
    fun `more videos join their row, one page at a time`() = runTest {
        val answer = CompletableDeferred<VideoPage>()
        var asked = 0
        val loader = loader()
        send(row("a", "1"), row("b", "2", next = { asked++; answer.await() }))

        loader.loadMore(0) // Has no more.
        loader.loadMore(1)
        loader.loadMore(1)
        runCurrent()
        assertEquals(1, asked)

        answer.complete(page("2", "3"))
        runCurrent()
        assertEquals(listOf("2", "3"), loader.ids(1))
        loader.loadMore(1)
        runCurrent()
        assertEquals(1, asked)
        loader.loadMore(7)
    }

    @Test
    fun `a page that cannot be read leaves the row, and is asked for again`() = runTest {
        var broken = true
        val loader = loader()
        send(row("a", "1", next = { if (broken) throw IllegalStateException("no network") else page("2") }))

        loader.loadMore(0)
        runCurrent()
        assertEquals(listOf("1"), loader.ids())

        broken = false
        loader.loadMore(0)
        runCurrent()
        assertEquals(listOf("1", "2"), loader.ids())
    }

    @Test
    fun `an empty last page while offline does not end the row`() = runTest {
        val loader = loader()
        send(row("a", "1", next = { if (connection.online.value) page("2") else page() }))

        connection.online.value = false
        loader.loadMore(0)
        runCurrent()
        connection.online.value = true
        loader.loadMore(0)
        runCurrent()
        assertEquals(listOf("1", "2"), loader.ids())
    }

    @Test
    fun `a page that adds nothing is followed by the next at once`() = runTest {
        val loader = loader()
        send(row("a", "1", next = { page("1", next = { page(next = { page("2") }) }) }))

        loader.loadMore(0)
        runCurrent()

        assertEquals(listOf("1", "2"), loader.ids())
    }

    @Test
    fun `a row that only gets empty pages is not asked for ever`() = runTest {
        var asked = 0
        lateinit var empty: NextPage<Video>
        empty = NextPage { asked++; page(next = empty) }
        val loader = loader()
        send(row("a", "1", next = empty))

        loader.loadMore(0)
        runCurrent()

        assertEquals(5, asked)
    }

    @Test
    fun `a part that arrives after a row has grown keeps what the row gained`() = runTest {
        val first = row("a", "1", next = { page("2") })
        val loader = loader()
        send(first)
        loader.loadMore(0)
        runCurrent()

        send(first, row("b", "3"))

        assertEquals(listOf("1", "2"), loader.ids(0))
        assertEquals(listOf("3"), loader.ids(1))
    }

    @Test
    fun `a page you come back to after an hour loads again`() = runTest {
        val loader = loader()
        send(row("a", "1"))
        clock += 60 * 60 * 1000
        loader.onShown()
        runCurrent()
        assertEquals(1, loads.size)

        clock += 1
        loader.onShown()
        runCurrent()
        assertEquals(2, loads.size)
        assertEquals(FeedState.Loading, loader.state.value)
        loader.onShown()
        runCurrent()
        assertEquals(2, loads.size)
    }

    @Test
    fun `an empty page is asked for again when it next shows, since a list that failed may look like one`() = runTest {
        val loader = loader()
        end()
        assertEquals(FeedState.Empty, loader.state.value)

        loader.onShown()
        runCurrent()
        assertEquals(FeedState.Loading, loader.state.value)
        send(row("a", "1"))
        loader.onShown()
        runCurrent()

        assertEquals(listOf("1"), loader.ids())
        assertEquals(2, loads.size)
    }

    @Test
    fun `a page that is out of date loads again when it next shows`() = runTest {
        val loader = loader()
        send(row("a", "1"))
        loader.expire()
        runCurrent()
        assertEquals(listOf("1"), loader.ids())

        loader.onShown()
        loader.onShown()
        runCurrent()

        assertEquals(2, loads.size)
    }

    @Test
    fun `a reload drops what the older one still sends`() = runTest {
        val old = CompletableDeferred<VideoPage>()
        val loader = loader()
        send(row("old", "1", next = { old.await() }))
        loader.loadMore(0)
        loader.reload()
        runCurrent()

        send(row("old", "1"), row("old", "2"), load = 0)
        old.complete(page("9"))
        runCurrent()
        assertEquals(FeedState.Loading, loader.state.value)

        send(row("new", "3"))
        assertEquals(listOf("3"), loader.ids())
    }
}
