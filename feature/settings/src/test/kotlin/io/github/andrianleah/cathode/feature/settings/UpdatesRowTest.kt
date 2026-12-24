package io.github.andrianleah.cathode.feature.settings

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.model.NewVersion
import io.github.andrianleah.cathode.core.model.UpdateState
import io.github.andrianleah.cathode.core.navigation.LocalQuiet
import io.github.andrianleah.cathode.core.navigation.Quiet
import io.github.andrianleah.cathode.core.testing.FakeUpdates
import io.github.andrianleah.cathode.core.testing.TvRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals

/** Updates, the seventh row. The places are those of the drawings 11 to 14 of casting and updates, in their px. */
@RunWith(RobolectricTestRunner::class)
class UpdatesRowTest {
    @get:Rule val tv = TvRule()

    private val updates = FakeUpdates()
    private val quiet = Quiet()

    /** The page with the focus on the row, unless it goes [down] less far. */
    private fun show(down: Int = 6) {
        tv.compose.mainClock.autoAdvance = false // What turns while it looks never ends.
        tv.show { CompositionLocalProvider(LocalQuiet provides quiet) { CathodeTheme { Page(updates = updates) } } }
        tv.settle()
        repeat(down) {
            tv.press(Key.DirectionDown)
            tv.compose.mainClock.advanceTimeBy(100)
        }
        tv.settle()
    }

    private fun says(state: UpdateState): List<String> {
        updates.state.value = state
        return tv.beside()
    }

    @Test
    fun `the row says which version this is, and OK looks for a newer one`() {
        show()
        assertEquals("Updates, Version 1.0", tv.focused())
        tv.press(Key.DirectionCenter)
        tv.settle()
        assertEquals(listOf(true), updates.looks)
        assertEquals("Updates, Version 1.0", tv.focused())
    }

    @Test
    fun `what OK looks for may be asked about at once`() {
        show()
        assertEquals(false, quiet.now.value)
        tv.press(Key.DirectionCenter)
        assertEquals(true, quiet.now.value)
    }

    @Test
    fun `beside it stands how the look goes`() {
        show()
        val daily = listOf("Cathode looks for a new version once a day. Press OK to look now.")
        assertEquals(daily, tv.beside())
        assertEquals(Offset(1136f, 152f), tv.bounds("line 0").topLeft)
        assertEquals(listOf("Looking for a new version"), says(UpdateState.Looking))
        assertEquals(Rect(1136f, 148f, 1184f, 196f), tv.bounds("loading"))
        assertEquals(listOf("Cathode is up to date."), says(UpdateState.UpToDate))
        assertEquals(Offset(1136f, 152f), tv.bounds("line 0").topLeft)
        says(UpdateState.Looking)
        assertEquals(listOf("No answer. Check the TV's connection, then press OK to try again."), says(UpdateState.NoAnswer))
        // The question of a newer one stands over the page; what is behind it is as at rest.
        assertEquals(daily, says(UpdateState.Ready(NewVersion("1.1", emptyList()))))
    }

    @Test
    fun `nothing turns out of sight while it looks`() {
        show(down = 5)
        fun turning(moving: () -> Unit) = tv.composed("LoadingLine") {
            moving()
            tv.settle()
        }
        assertEquals(0, turning { updates.state.value = UpdateState.Looking })
        assertEquals(1, turning { tv.press(Key.DirectionDown) })
    }

    @Test
    fun `a download makes nothing of the page again as it goes on`() {
        show()
        val version = NewVersion("1.1", emptyList())
        updates.state.value = UpdateState.Downloading(version, 0, 14)
        tv.settle()
        for (what in listOf("SettingsPage", "Rows", "ListRow", "UpdatesPane", "Lines")) {
            val made = tv.composed(what) {
                (1L..4L).forEach {
                    updates.state.value = UpdateState.Downloading(version, it, 14)
                    tv.compose.mainClock.advanceTimeBy(100)
                }
            }
            assertEquals(0, made, what)
        }
    }
}
