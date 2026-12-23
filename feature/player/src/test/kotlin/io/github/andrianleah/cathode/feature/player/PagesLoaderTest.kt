package io.github.andrianleah.cathode.feature.player

import io.github.andrianleah.cathode.core.model.Page
import io.github.andrianleah.cathode.core.model.Pages
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.io.IOException
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class PagesLoaderTest {
    private var asked = 0

    /** Pages of [these], one after the other; null is one that fails the first time it is asked for. */
    private fun pages(vararg these: List<Int>?, from: Int = 0): Pages<Int> {
        var failed = false
        return Pages {
            asked++
            val items = these[from] ?: if (failed) listOf(100 + from) else throw IOException("no way").also { failed = true }
            Page(items, if (from < these.lastIndex) pages(*these, from = from + 1) else null)
        }
    }

    private fun TestScope.loader(first: Pages<Int>) = PagesLoader(first, backgroundScope) { it }

    private fun TestScope.after(what: () -> Unit) {
        what()
        runCurrent()
    }

    @Test
    fun `nothing is asked for until it has to be, then a page at a time to the last`() = runTest {
        val loader = loader(pages(listOf(1, 2), listOf(3), listOf(4)))
        runCurrent()
        assertEquals(0, asked)
        assertEquals(Listed.Loading, loader.state.value)

        after { loader.reload() }
        assertEquals(Listed.Items(listOf(1, 2), more = true), loader.state.value)
        after { loader.more() }
        assertEquals(Listed.Items(listOf(1, 2, 3), more = true), loader.state.value)
        after { loader.more() }
        assertEquals(Listed.Items(listOf(1, 2, 3, 4), more = false), loader.state.value)
        after { loader.more() }
        assertEquals(3, asked)
    }

    @Test
    fun `what comes twice is there once`() = runTest {
        val loader = loader(pages(listOf(1, 2, 2), listOf(2, 3, 1)))
        after { loader.reload() }
        after { loader.more() }
        assertEquals(Listed.Items(listOf(1, 2, 3), more = false), loader.state.value)
    }

    @Test
    fun `asked twice while a page is on its way, it asks once`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val loader = loader(Pages { Page(listOf(1), Pages { asked++; gate.await(); Page(listOf(2), null) }) })
        after { loader.reload() }
        after { loader.more() }
        after { loader.more() }
        after { loader.reload() }
        assertEquals(1, asked)

        after { gate.complete(Unit) }
        assertEquals(Listed.Items(listOf(1, 2), more = false), loader.state.value)
    }

    @Test
    fun `a first page that fails can be asked for again`() = runTest {
        val loader = loader(pages(null, listOf(1)))
        after { loader.reload() }
        assertEquals(Listed.Failed, loader.state.value)
        after { loader.more() }
        assertEquals(1, asked)

        loader.reload()
        assertEquals(Listed.Loading, loader.state.value)
        runCurrent()
        assertEquals(Listed.Items(listOf(100), more = true), loader.state.value)
    }

    @Test
    fun `a later page that fails leaves what is there, and the next step asks for it again`() = runTest {
        val loader = loader(pages(listOf(1), null, listOf(2)))
        after { loader.reload() }
        after { loader.more() }
        assertEquals(Listed.Items(listOf(1), more = true), loader.state.value)

        after { loader.more() }
        assertEquals(Listed.Items(listOf(1, 101), more = true), loader.state.value)
    }

    @Test
    fun `none at all is a list of nothing`() = runTest {
        val loader = loader(pages(emptyList()))
        after { loader.reload() }
        assertEquals(Listed.Items(emptyList(), more = false), loader.state.value)
    }

    @Test
    fun `up to five pages without anything new are passed over, then it waits to be asked`() = runTest {
        val none = emptyList<Int>()
        val loader = loader(pages(listOf(1), none, listOf(1), none, none, listOf(2), none, none, none, none, none, listOf(3)))
        after { loader.reload() }
        after { loader.more() }
        assertEquals(Listed.Items(listOf(1, 2), more = true), loader.state.value)

        after { loader.more() }
        assertEquals(Listed.Items(listOf(1, 2), more = true), loader.state.value)
        assertEquals(11, asked)
        after { loader.more() }
        assertEquals(Listed.Items(listOf(1, 2, 3), more = false), loader.state.value)
    }
}
