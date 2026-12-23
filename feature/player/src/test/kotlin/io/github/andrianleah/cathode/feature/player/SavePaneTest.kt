package io.github.andrianleah.cathode.feature.player

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onNodeWithText
import io.github.andrianleah.cathode.core.model.Opinion
import io.github.andrianleah.cathode.core.model.PlaylistChoice
import io.github.andrianleah.cathode.core.model.YourSide
import io.github.andrianleah.cathode.core.testing.PlayerSamples
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import org.junit.Test
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Drawing 17's playlists beside the video, where the drawing has them, in px. */
class SavePaneTest : PlayerScreenTest() {
    private val lists = MutableStateFlow(PlayerSamples.playlists)

    private fun showSave() {
        player.state.value = PlayerSamples.video.copy(yours = YourSide(subscribed = true, Opinion.None))
        show()
        open("save")
    }

    private fun playlist(name: String) = tv.compose.onNode(hasText(name) and isToggleable())

    private fun assertOn(name: String) = playlist(name).assertIsFocused().let { }

    @Test
    fun `your playlists are there, with the focus on the first`() {
        player.yourPlaylists = lists
        showSave()

        assertOn("Watch later")
        playlist("Watch later").assertIsOff()
        playlist("Night skies").assertIsOn()
        assertEquals(listOf(216f, 304f, 392f, 480f), PlayerSamples.playlists.map { playlist(it.title).fetchSemanticsNode().positionInRoot.y })
        tv.savePicture("save-to")
    }

    @Test
    fun `OK puts the video in one, or takes it out, and the focus stays`() {
        player.yourPlaylists = lists
        showSave()
        tv.press(Key.DirectionCenter)
        assertCalls("setSaved WL true")

        tv.compose.runOnIdle { lists.update { all -> all.map { if (it.id == "WL") it.copy(has = true) else it } } }

        assertOn("Watch later")
        playlist("Watch later").assertIsOn()
        tv.press(Key.DirectionDown)
        tv.press(Key.DirectionCenter)
        assertCalls("setSaved night-skies false")
        assertOn("Night skies")
    }

    @Test
    fun `until they are there something moves, and has the focus`() {
        val waited = MutableStateFlow<List<PlaylistChoice>?>(null)
        player.yourPlaylists = waited.filterNotNull()
        showSave()
        assertThere("loading")
        assertHasFocus()

        waited.value = PlayerSamples.playlists
        later(1_000)

        assertGone("loading")
        assertOn("Watch later")
    }

    @Test
    fun `when they cannot be read it says so, and asks again`() {
        var asked = 0
        player.yourPlaylists = flow { if (++asked == 1) throw IOException("no way") else emit(PlayerSamples.playlists) }
        showSave()
        tv.compose.onNodeWithText("Your playlists didn't load. Check the connection, or try again in a moment.").assertExists()
        assertFocused("says action")

        tv.press(Key.DirectionCenter)

        assertGone("says")
        assertOn("Watch later")
        assertEquals(2, asked)
    }

    @Test
    fun `without any it says so`() {
        player.yourPlaylists = flowOf(emptyList())
        showSave()

        tv.compose.onNodeWithText("No playlists yet.").assertExists()
        assertHasFocus()
        tv.back()
        assertControls(focus = "save")
    }

    @Test
    fun `thirty of them scroll, and only those that show are there`() {
        player.yourPlaylists = flowOf(List(30) { PlaylistChoice("$it", "Playlist $it", has = it % 7 == 0) })
        showSave()
        val there = tv.compose.onAllNodes(isToggleable()).fetchSemanticsNodes().size
        assertTrue(there <= 14, "$there playlists")

        tv.press(Key.DirectionDown, times = 15)
        assertOn("Playlist 15")
        val at = playlist("Playlist 15").fetchSemanticsNode().positionInRoot.y
        assertTrue(at + 80 <= 1080 - 159, "at $at")

        tv.press(Key.DirectionDown, times = 20)
        assertOn("Playlist 29")
    }
}
