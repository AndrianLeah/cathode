package io.github.andrianleah.cathode.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class VideoRowTest {
    private fun video(id: String) = Video(id, "Title $id", "Channel", "", null, null, null)
    private fun videos(vararg ids: String) = ids.map(::video)
    private val next = NextPage { VideoPage(emptyList(), null) }

    @Test
    fun `a page adds its videos and brings the next one`() {
        val row = VideoRow("Row", videos("a", "b"), next = null) + VideoPage(videos("c"), next)

        assertEquals(listOf("a", "b", "c"), row.videos.map { it.id })
        assertSame(next, row.next)
        assertEquals("Row", row.title)
    }

    @Test
    fun `a page leaves out the videos the row already has, and its own repeats`() {
        val row = VideoRow("Row", videos("a", "b")) + VideoPage(videos("b", "c", "c"), null)

        assertEquals(listOf("a", "b", "c"), row.videos.map { it.id })
    }

    @Test
    fun `what the row already shows stays as it is, even a video sent twice`() {
        // A card is known by its place in the row: taking one away would move the focus.
        val row = VideoRow("Row", videos("a", "a")) + VideoPage(videos("b"), null)

        assertEquals(listOf("a", "a", "b"), row.videos.map { it.id })
    }
}
