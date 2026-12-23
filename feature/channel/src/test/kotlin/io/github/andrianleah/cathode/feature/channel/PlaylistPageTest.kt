package io.github.andrianleah.cathode.feature.channel

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import io.github.andrianleah.cathode.core.designsystem.component.Rail
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.model.Playlist
import io.github.andrianleah.cathode.core.model.PlaylistPlace
import io.github.andrianleah.cathode.core.model.Video
import io.github.andrianleah.cathode.core.testing.ChannelSamples
import io.github.andrianleah.cathode.core.testing.FakeConnection
import io.github.andrianleah.cathode.core.testing.FakeLists
import io.github.andrianleah.cathode.core.testing.RailSamples
import io.github.andrianleah.cathode.core.testing.TvRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class PlaylistPageTest {
    @get:Rule val tv = TvRule()

    private var lists = FakeLists(emptyList(), mapOf("sea" to ChannelSamples.seaVideos))
    private val opened = mutableListOf<Video>()

    private fun show(playlist: Playlist = ChannelSamples.sea) {
        val model = PlaylistViewModel(playlist, lists, FakeConnection())
        tv.show {
            CathodeTheme {
                PlaylistPage(model) { opened += it }
                Rail(RailSamples.signedIn, selected = 1, open = false, onSelect = {})
            }
        }
    }

    /** Outside the cards, which say theirs as a whole. */
    private fun says(vararg words: String) = words.forEach { tv.compose.onNodeWithText(it).assertExists() }

    @Test
    fun `its name, whose it is, how many videos, and those in one row, as draft 13`() {
        show()
        says("The sea, without a word", "Quiet Hours · 11 videos")
        assertEquals(256f, tv.bounds("picture", inside = "card 0 0").top)
        tv.compose.onNodeWithTag("card 0 0").assertIsFocused()
        tv.waitForTone(Rect(165f, 540f, 172f, 600f))
        tv.savePicture("13-channel-a-playlist")
    }

    @Test
    fun `OK plays the video at its place in the list, so that the next one follows`() {
        show()
        tv.press(Key.DirectionRight, times = 2)
        tv.press(Key.DirectionCenter)
        assertEquals(PlaylistPlace("sea", 2), opened.single().place)
    }

    @Test
    fun `it says only what the service does`() {
        show(ChannelSamples.sea.copy(by = "", count = null))
        assertEquals(256f, tv.bounds("picture", inside = "card 0 0").top)
        tv.compose.onNodeWithText("·", substring = true).assertDoesNotExist()
    }

    @Test
    fun `an empty one says so under its name`() {
        lists = FakeLists(emptyList())
        show()
        says("The sea, without a word", "Nothing in it yet", "The videos in this playlist show up here.")
    }
}
