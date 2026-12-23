package io.github.andrianleah.cathode.core.engine

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class WishTest {
    private val asked = mutableListOf<String>()
    private val answers = mutableListOf<CompletableDeferred<Unit>>()
    private val shown = mutableListOf<Boolean>()
    private val wish = Wish(false, CoroutineScope(Dispatchers.Unconfined), shown::add) { from, to ->
        asked += "$from to $to"
        CompletableDeferred<Unit>().also(answers::add).await()
    }

    private fun accept() = answers.last().complete(Unit)
    private fun refuse() = answers.last().completeExceptionally(IOException("gone"))

    @Test
    fun `it shows at once, and is asked for once`() {
        wish.set(true)
        assertEquals(listOf(true) to listOf("false to true"), shown to asked)

        accept()
        wish.set(true)

        assertEquals(1, asked.size)
        assertEquals(true, shown.last())
    }

    @Test
    fun `while the first is on its way, only the last word counts`() {
        wish.set(true)
        wish.set(false)
        wish.set(true)

        accept()

        assertEquals(listOf("false to true"), asked)
        assertEquals(true, shown.last())
    }

    @Test
    fun `what is refused goes back, unless you have asked for something else since`() {
        wish.set(true)
        refuse()
        assertEquals(listOf(true, false), shown)

        wish.set(true)
        wish.set(false)
        refuse()

        assertEquals(2, asked.size)
        assertEquals(false, shown.last())
    }

    @Test
    fun `what the service says later counts, but not over what is on its way to it`() {
        wish.learn(true)
        assertEquals(listOf(true), shown)

        wish.set(false)
        wish.learn(true)
        assertEquals(false, shown.last())

        accept()
        assertEquals(listOf("true to false"), asked)
        assertEquals(false, shown.last())
    }
}
