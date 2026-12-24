package io.github.andrianleah.cathode.feature.channel

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import io.github.andrianleah.cathode.core.designsystem.component.Rail
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.model.Card
import io.github.andrianleah.cathode.core.model.CardRow
import io.github.andrianleah.cathode.core.model.Channel
import io.github.andrianleah.cathode.core.navigation.ChannelRoute
import io.github.andrianleah.cathode.core.navigation.open
import io.github.andrianleah.cathode.core.navigation.page
import io.github.andrianleah.cathode.core.testing.ChannelSamples
import io.github.andrianleah.cathode.core.testing.FakeChannels
import io.github.andrianleah.cathode.core.testing.FakeConnection
import io.github.andrianleah.cathode.core.testing.RailSamples
import io.github.andrianleah.cathode.core.testing.TvRule
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class ChannelPageTest {
    @get:Rule val tv = TvRule()

    private val connection = FakeConnection()
    private val channels = FakeChannels(subscribed = false) { flowOf(ChannelSamples.videos) }
    private val opened = mutableListOf<Card>()
    private lateinit var navController: NavHostController

    /** The page of [channel], from which other channels open. */
    private fun show(channel: Channel = ChannelSamples.quietHours, rail: Boolean = false) = tv.show {
        CathodeTheme {
            navController = rememberNavController()
            NavHost(navController, ChannelRoute(channel)) {
                page<ChannelRoute> {
                    val model = viewModel { ChannelViewModel(createSavedStateHandle(), channels, connection) }
                    ChannelPage(model) { card -> navController.open(card) { opened += it } }
                }
            }
            if (rail) Rail(RailSamples.signedIn, selected = 1, open = false, onSelect = {})
        }
    }

    private fun assertFocused(tag: String) = tv.compose.onNodeWithTag(tag).assertIsFocused()

    /** Outside the cards, which say theirs as a whole. */
    private fun says(vararg words: String) = words.forEach { tv.compose.onNodeWithText(it).assertExists() }

    @Test
    fun `its name and its rows, as drawing 23 and draft 11`() {
        show(rail = true)
        says("Quiet Hours", "412K subscribers", "Subscribe")
        assertEquals(Rect(176f, 52f, 368f, 244f), tv.bounds("channel's picture"))
        assertEquals(Pair(416f, 48f), tv.bounds("channel's name").run { left to top })
        assertEquals(Pair(416f, 168f), tv.bounds("action").run { left to top })
        assertEquals(376f, tv.bounds("picture", inside = "card 0 0").top)
        assertEquals(496f, tv.bounds("picture", inside = "card 0 1").width)
        assertFocused("card 0 0")
        tv.waitForTone(Rect(165f, 640f, 172f, 700f))
        tv.savePicture("23-channel-page")

        tv.press(Key.DirectionUp)
        assertFocused("action")
        tv.savePicture("11-channel-not-subscribed")
    }

    @Test
    fun `its playlists and other channels, as draft 12`() {
        channels.page = { flowOf(ChannelSamples.videos + ChannelSamples.others) }
        show(rail = true)
        tv.press(Key.DirectionDown, times = 2)
        assertFocused("card 2 0")
        tv.waitForTone(Rect(165f, 420f, 172f, 480f))
        tv.savePicture("12-channel-playlists-and-other-channels")
    }

    @Test
    fun `who it is stands there at once, while its rows are on their way`() {
        val rows = MutableSharedFlow<List<CardRow<Card>>>()
        channels.page = { rows }
        channels.subscribed.value = null
        tv.compose.mainClock.autoAdvance = false // While it waits the page turns for ever.
        show()
        tv.compose.mainClock.advanceTimeBy(1_000)
        says("Quiet Hours", "412K subscribers")
        tv.compose.onNodeWithTag("action").assertDoesNotExist()
    }

    @Test
    fun `the button comes when it is known, and moves neither the rows nor the focus`() {
        channels.subscribed.value = null
        show()
        val before = listOf(tv.bounds("channel's picture"), tv.bounds("channel's name"), tv.bounds("card 0 0"))
        tv.press(Key.DirectionUp) // To nothing.
        assertFocused("card 0 0")

        channels.subscribed.value = true
        tv.compose.waitForIdle()

        says("Subscribed")
        assertEquals(before, listOf(tv.bounds("channel's picture"), tv.bounds("channel's name"), tv.bounds("card 0 0")))
        assertFocused("card 0 0")
    }

    @Test
    fun `Up goes to the button, OK subscribes and no longer, Down goes back to the card it was left on`() {
        show()
        tv.press(Key.DirectionRight)
        tv.press(Key.DirectionUp)
        assertFocused("action")

        tv.press(Key.DirectionCenter)
        assertEquals(true, channels.subscribed.value)
        says("Subscribed")
        assertFocused("action")

        tv.press(Key.DirectionCenter)
        assertEquals(false, channels.subscribed.value)
        says("Subscribe")

        tv.press(Key.DirectionDown)
        assertFocused("card 0 1")
    }

    @Test
    fun `when who watched signs out the button goes, and the focus does not get lost`() {
        show()
        tv.press(Key.DirectionUp)
        channels.subscribed.value = null
        tv.compose.waitForIdle()
        assertFocused("card 0 0")
    }

    @Test
    fun `a long name ends in three dots before the screen does`() {
        show(ChannelSamples.quietHours.copy(title = "The quietest hours of a very long night by the sea, every night of the year"))
        assertTrue(tv.bounds("channel's name").right <= 1920f - 96f, "${tv.bounds("channel's name")}")
        assertEquals(104f, tv.bounds("channel's name").height)
        assertEquals(376f, tv.bounds("picture", inside = "card 0 0").top)
    }

    @Test
    fun `without what the service left out nothing is out of place`() {
        channels.subscribed.value = null
        show(Channel("c", "", "", null))
        assertFocused("card 0 0")
        assertEquals(376f, tv.bounds("picture", inside = "card 0 0").top)
    }

    @Test
    fun `a channel without videos says so under its name, and its button has the focus`() {
        channels.page = { flowOf(emptyList()) }
        show()
        says("Quiet Hours", "No videos yet", "What this channel posts shows up here.")
        assertFocused("action")
    }

    @Test
    fun `offline and an error stand under its name too`() {
        channels.page = { flow { throw IOException() } }
        connection.online.value = false
        show()
        says("Quiet Hours", "You're offline")

        connection.online.value = true
        tv.compose.waitForIdle()
        says("Quiet Hours", "Try again")
    }

    @Test
    fun `from channel to channel to channel, and Back to each as it was left`() {
        val names = listOf("one", "two", "three")
        channels.page = { channel ->
            flowOf(listOf(CardRow("Other channels", names.map { Channel("$it of ${channel.id}", it, "", null) })))
        }
        show()
        listOf(1, 2, 0).forEach { card ->
            tv.press(Key.DirectionRight, times = card)
            assertFocused("card 0 $card")
            tv.press(Key.DirectionCenter)
            tv.compose.waitForIdle()
        }
        assertEquals(4, shown())
        says("one")

        listOf(0, 2, 1).forEach { card ->
            tv.back()
            tv.compose.waitForIdle()
            assertFocused("card 0 $card")
        }
        assertEquals(1, shown())
        says("Quiet Hours")
    }

    private fun shown() = tv.compose.runOnIdle { navController.currentBackStack.value.count { it.destination.hasRoute<ChannelRoute>() } }

    @Test
    fun `OK on a video plays it`() {
        show()
        tv.press(Key.DirectionCenter)
        assertEquals(listOf(ChannelSamples.videos[0].cards[0]), opened)
    }
}
