package io.github.andrianleah.cathode.feature.home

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
class HomePageTest {
    @get:Rule val tv = TvRule()

    private val opened = mutableListOf<Video>()

    private fun show() {
        val feed = FeedLoader({ flowOf(Samples.home) }, FakeConnection(), CoroutineScope(Dispatchers.Main.immediate))
        tv.show { CathodeTheme { HomePage(feed, onOpen = { opened += it }) } }
    }

    @Test
    fun `OK opens the video, once`() {
        show()
        tv.press(Key.DirectionRight)
        tv.press(Key.DirectionCenter)
        assertEquals(listOf(Samples.home[0].videos[1]), opened)
    }

    @Test
    fun `Back goes to the first card, and from there leaves`() {
        show()
        tv.press(Key.DirectionDown)
        tv.press(Key.DirectionRight)
        tv.back()
        tv.compose.onNodeWithTag("card 0 0").assertIsFocused()
        assertEquals(false, tv.left)

        tv.back()
        assertEquals(true, tv.left)
    }
}
