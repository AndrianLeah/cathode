package io.github.andrianleah.cathode.feature.library

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import io.github.andrianleah.cathode.core.designsystem.component.Rail
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.designsystem.theme.WithLanguage
import io.github.andrianleah.cathode.core.model.Account
import io.github.andrianleah.cathode.core.model.VideoList
import io.github.andrianleah.cathode.core.model.VideoList.Kind
import io.github.andrianleah.cathode.core.testing.AccountSamples.maya
import io.github.andrianleah.cathode.core.testing.FakeAccounts
import io.github.andrianleah.cathode.core.testing.FakeConnection
import io.github.andrianleah.cathode.core.testing.FakeLists
import io.github.andrianleah.cathode.core.testing.ListSamples
import io.github.andrianleah.cathode.core.testing.RailSamples
import io.github.andrianleah.cathode.core.testing.TvRule
import io.github.andrianleah.cathode.core.testing.assertFits
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class LibraryPageTest {
    @get:Rule val tv = TvRule()

    private var lists = FakeLists(ListSamples.library, mapOf("history" to ListSamples.history))
    private val opened = mutableListOf<String>()
    private var signIns = 0
    private var speaks by mutableStateOf(Locale.ENGLISH)

    private fun show(vararg accounts: Account) {
        val fake = FakeAccounts(*accounts)
        tv.show {
            CathodeTheme {
                WithLanguage(speaks) {
                    LibraryPage(
                        remember { LibraryViewModel(lists, fake, FakeConnection()) },
                        onOpen = { opened += it.id },
                        onSignIn = { signIns++ },
                    )
                }
                Rail(if (accounts.isEmpty()) RailSamples.english else RailSamples.signedIn, selected = 5, open = false, onSelect = {})
            }
        }
    }

    /** Goes to the [index]th list from the one before it, and waits for its videos. */
    private fun down(index: Int) {
        tv.press(Key.DirectionDown)
        tv.compose.mainClock.advanceTimeBy(1_000)
        tv.compose.onNodeWithTag("list $index").assertIsFocused()
    }

    @Test
    fun `your lists, with what you watched beside them, are drawing 24`() {
        show(maya)
        tv.press(Key.DirectionRight)
        tv.waitForTone(Rect(990f, 470f, 1000f, 480f))

        val names = listOf("History", "Watch later", "Liked videos", "Night skies", "Quiet evenings", "Weekend trips")
        names.forEachIndexed { index, name ->
            tv.compose.onNodeWithContentDescription(name).assertExists()
            tv.compose.onNodeWithTag("list $index").assertExists()
        }
        tv.savePicture("24-library")
        tv.press(Key.DirectionCenter)
        assertEquals(listOf("cabin-roof"), opened)
    }

    @Test
    fun `an empty list says what would be in it, as drawing 39`() {
        lists = FakeLists(ListSamples.library)
        show(maya)

        fun says(title: String, body: String) {
            tv.compose.onNodeWithText(title).assertExists()
            tv.compose.onNodeWithText(body).assertExists()
        }
        says("Nothing watched yet", "The videos you watch show up here.")
        down(1)
        says("Nothing saved yet", "Videos you save to Watch later wait here for you.")
        tv.savePicture("39-empty-watch-later")
        down(2)
        says("No liked videos yet", "The videos you like show up here.")
        down(3)
        says("Nothing in it yet", "The videos you add to this playlist show up here.")
    }

    @Test
    fun `two playlists of the same name are two lists`() {
        val twice = listOf("1", "2").map { VideoList(it, Kind.Playlist, "Music") }
        lists = FakeLists(ListSamples.library.take(1) + twice, mapOf("1" to ListSamples.quietHours, "2" to ListSamples.all))
        show(maya)
        down(1)
        tv.compose.onNodeWithContentDescription("Rain all night", substring = true).assertExists()

        down(2)

        tv.compose.onNodeWithContentDescription("What the river carries", substring = true).assertExists()
    }

    @Test
    fun `signed out it says what signing in would show, as drawing 37`() {
        show()

        tv.compose.onNodeWithText("Sign in to see your Library").assertExists()
        tv.savePicture("37-signed-out-library")
        tv.press(Key.DirectionCenter)
        assertEquals(1, signIns)
        assertEquals(0, lists.asked)
    }

    @Test
    fun `on the rail it stands after Live`() {
        assertEquals(5, LibraryFeature.entry(opener = {}).railEntry?.order)
    }

    @Test
    fun `the lists and what an empty one says fit in every language`() {
        lists = FakeLists(ListSamples.library)
        show(maya)
        tv.assertFits { speaks = it }
        (1..3).forEach {
            down(it)
            tv.assertFits { language -> speaks = language }
        }
    }

    @Test
    fun `so does what signing in is for`() {
        show()
        tv.assertFits { speaks = it }
    }
}
