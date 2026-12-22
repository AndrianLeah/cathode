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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class HomePageTest {
    @get:Rule val tv = TvRule()

    private val opened = mutableListOf<Video>()

    private val there = MutableStateFlow(true) // Whether the service has answered.
    private val feed by lazy {
        val source = { there.filter { it }.map { Samples.home } }
        FeedLoader(source, FakeConnection(), CoroutineScope(Dispatchers.Main.immediate))
    }

    private fun show() {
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

    @Test
    fun `Back does so from the first row too`() {
        show()
        tv.press(Key.DirectionRight, times = 3)

        assertBackGoesToTheFirstCardAndThenLeaves()
    }

    @Test
    fun `and in an app that had to stop`() {
        show()
        tv.press(Key.DirectionRight, times = 3)
        tv.restore()
        tv.compose.onNodeWithTag("card 0 3").assertIsFocused()

        assertBackGoesToTheFirstCardAndThenLeaves()
    }

    @Test
    fun `once the page has loaded again Back leaves, as it starts from its first card`() {
        show()
        tv.press(Key.DirectionDown)
        tv.press(Key.DirectionUp)
        tv.press(Key.DirectionRight, times = 3)
        tv.compose.mainClock.autoAdvance = false // While it waits the page turns for ever.
        tv.compose.runOnUiThread { there.value = false; feed.reload() }
        tv.compose.mainClock.advanceTimeBy(100)
        there.value = true
        tv.compose.mainClock.advanceTimeBy(1_000)
        tv.compose.mainClock.autoAdvance = true
        tv.compose.onNodeWithTag("card 0 0").assertIsFocused()

        tv.back()

        assertEquals(true, tv.left)
    }

    private fun assertBackGoesToTheFirstCardAndThenLeaves() {
        tv.back()
        tv.compose.onNodeWithTag("card 0 0").assertIsFocused()
        assertEquals(false, tv.left)

        tv.back()
        assertEquals(true, tv.left)
    }
}
