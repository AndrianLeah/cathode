package io.github.andrianleah.cathode.feature.live

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithTag
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.feed.FeedLoader
import io.github.andrianleah.cathode.core.model.Video
import io.github.andrianleah.cathode.core.testing.FakeConnection
import io.github.andrianleah.cathode.core.testing.Samples
import io.github.andrianleah.cathode.core.testing.TvRule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class LivePageTest {
    @get:Rule val tv = TvRule()

    private val opened = mutableListOf<Video>()

    private fun show() {
        val feed = FeedLoader({ flowOf(Samples.live) }, FakeConnection(), CoroutineScope(Dispatchers.Main.immediate))
        tv.show { CathodeTheme { LivePage(feed, onOpen = { opened += it }) } }
    }

    @Test
    fun `OK opens the video, once`() {
        show()
        tv.press(Key.DirectionRight)
        tv.press(Key.DirectionCenter)
        assertEquals(listOf(Samples.live[0].cards[1]), opened)
    }

    @Test
    fun `its cards are as large as ever, whatever Home's are`() {
        show()
        assertEquals(496f, tv.bounds("picture", inside = "card 0 1").width, 1f)
    }

    @Test
    fun `Back is not its business`() {
        show()
        tv.press(Key.DirectionRight)
        tv.compose.onNodeWithTag("card 0 1").assertIsFocused()

        tv.back()

        assertEquals(true, tv.left)
    }
}
