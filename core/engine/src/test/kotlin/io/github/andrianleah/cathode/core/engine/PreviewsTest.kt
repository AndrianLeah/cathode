package io.github.andrianleah.cathode.core.engine

import com.liskovsoft.mediaserviceinterfaces.data.MediaItemStoryboard
import io.github.andrianleah.cathode.core.model.Preview
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

@OptIn(ExperimentalCoroutinesApi::class)
class PreviewsTest {
    /** Sheets of 5 × 5 pictures, one every [eachMs]. */
    private fun storyboard(eachMs: Int = 2_000) = object : MediaItemStoryboard {
        override fun getGroupDurationMS() = eachMs * 25
        override fun getGroupUrl(imgNum: Int) = "sheet $imgNum"
        override fun getGroupSize(): MediaItemStoryboard.Size =
            fake("getDurationEachMS" to eachMs, "getRowCount" to 5, "getColCount" to 5, "getStartNum" to 0, "getWidth" to 160, "getHeight" to 90)
    }

    @Test
    fun `a moment is a place on a sheet`() {
        assertEquals(Preview("sheet 0", 0, 0, 5, 5), storyboard().previewAt(0, 600_000))
        assertEquals(Preview("sheet 0", 4, 4, 5, 5), storyboard().previewAt(49_999, 600_000))
        assertEquals(Preview("sheet 1", 0, 1, 5, 5), storyboard().previewAt(61_000, 600_000))
    }

    @Test
    fun `past the last picture is the last, and before the first the first`() {
        // 61 s: pictures 0 to 30.
        assertEquals(Preview("sheet 1", 0, 1, 5, 5), storyboard().previewAt(61_000, 61_000))
        assertEquals(Preview("sheet 1", 0, 1, 5, 5), storyboard().previewAt(900_000, 61_000))
        assertEquals(Preview("sheet 0", 0, 0, 5, 5), storyboard().previewAt(-5, 61_000))
    }

    @Test
    fun `a sheet that does not say how long a picture lasts has none`() {
        assertNull(storyboard(eachMs = 0).previewAt(10_000, 60_000))
    }

    @Test
    fun `a video's sheets are asked for once, even when who asked first goes away`() = runTest {
        val answer = CompletableDeferred<MediaItemStoryboard?>()
        val asked = mutableListOf<String>()
        val storyboards = Storyboards(backgroundScope) { asked += it; answer.await() }

        val gone = launch { storyboards.of("a") }
        runCurrent()
        gone.cancel()
        val second = async { storyboards.of("a") }
        runCurrent()
        val board = storyboard()
        answer.complete(board)

        assertSame<MediaItemStoryboard?>(board, second.await())
        assertSame<MediaItemStoryboard?>(board, storyboards.of("a"))
        assertEquals(listOf("a"), asked)
        storyboards.of("b")
        assertEquals(listOf("a", "b"), asked)
    }

    @Test
    fun `sheets that could not be read are asked for again`() = runTest {
        var asked = 0
        val board = storyboard()
        val storyboards = Storyboards(backgroundScope) { if (asked++ == 0) throw IOException("no network") else board }

        assertNull(storyboards.of("a"))
        assertSame<MediaItemStoryboard?>(board, storyboards.of("a"))
    }
}
