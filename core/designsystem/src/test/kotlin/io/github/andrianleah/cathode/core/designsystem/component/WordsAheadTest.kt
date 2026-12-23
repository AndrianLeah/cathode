package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextStyle
import io.github.andrianleah.cathode.core.designsystem.token.Type
import io.github.andrianleah.cathode.core.model.Badge
import io.github.andrianleah.cathode.core.model.Card
import io.github.andrianleah.cathode.core.model.Channel
import io.github.andrianleah.cathode.core.model.Playlist
import io.github.andrianleah.cathode.core.model.Video
import io.github.andrianleah.cathode.core.testing.TvRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.assertEquals
import kotlin.test.assertFalse

@RunWith(RobolectricTestRunner::class)
class WordsAheadTest {
    @get:Rule val tv = TvRule()

    private class Read(val text: String, val style: TextStyle, val by: Thread)

    private val read = CopyOnWriteArrayList<Read>()
    private var videos by mutableStateOf<List<Card>>(listOf(video("a"), video("b")))

    private fun video(id: String, channel: String = "Channel $id") =
        Video(id, "Title $id", channel, "Details $id", Badge.Text("1:00"), null, null)

    private fun show(size: CardSize) = tv.show { WordsAhead(videos, size) { text, style -> read += Read(text, style, Thread.currentThread()) } }

    private fun waitFor(count: Int) = tv.compose.waitUntil(5_000) { read.size >= count }

    @Test
    fun `a card's words are read as they look at rest and with the focus`() {
        videos = listOf(video("a"))
        show(CardSize.Default)
        waitFor(6)
        val expected = listOf(
            "Title a" to Type.titleMedium, "Channel a" to Type.bodySmall, "Details a" to Type.bodySmall,
            "Title a" to Type.titleMediumIncreasedEmphasized, "Channel a" to Type.bodyMedium, "Details a" to Type.bodyMedium,
        )
        assertEquals(expected, read.map { it.text to it.style })
    }

    @Test
    fun `what looks the same both ways is read once, and what is not there is not`() {
        videos = listOf(video("a", channel = " "))
        show(CardSize.Compact)
        waitFor(3)
        tv.compose.waitForIdle()
        val expected = listOf("Title a" to Type.titleSmall, "Details a" to Type.bodySmall, "Title a" to Type.titleSmallIncreasedEmphasized)
        assertEquals(expected, read.map { it.text to it.style })
    }

    @Test
    fun `it happens on another thread, and as more videos come only theirs are read`() {
        show(CardSize.Default)
        waitFor(12)
        assertFalse(read.any { it.by == tv.compose.runOnIdle { Thread.currentThread() } })

        read.clear()
        videos = videos + video("c")
        tv.compose.waitForIdle() // So that Compose hears of it.
        waitFor(6)
        tv.compose.waitForIdle()
        assertEquals(setOf("Title c", "Channel c", "Details c"), read.map { it.text }.toSet())
    }

    @Test
    fun `those of channels and playlists are read too`() {
        videos = listOf(Channel("c", "Slow Timber", "412K subscribers", null), Playlist("p", "Every week", "Slow Timber", "17 videos", null))
        show(CardSize.Default)
        waitFor(10)
        tv.compose.waitForIdle()
        assertEquals(setOf("Slow Timber", "412K subscribers", "Every week", "Playlist"), read.map { it.text }.toSet())
    }
}
