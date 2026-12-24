package io.github.andrianleah.cathode.core.navigation

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.andrianleah.cathode.core.testing.TvRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class QuietTest {
    @get:Rule val tv = TvRule()

    private val quiet = Quiet()
    private var counts by mutableStateOf(true)
    private var reads by mutableStateOf(false)
    private var whole by mutableStateOf(false)

    private fun show() {
        tv.compose.mainClock.autoAdvance = false
        tv.show {
            if (counts) LaunchedEffect(Unit) { quiet.count() }
            CompositionLocalProvider(LocalQuiet provides quiet) {
                if (reads) Undisturbed()
                if (whole) TakeFullScreen()
            }
        }
        after(0)
    }

    /** Goes on for [ms], and the frame or two that it takes to be told. */
    private fun after(ms: Long) {
        tv.compose.waitForIdle() // For what the test has changed.
        tv.compose.mainClock.advanceTimeBy(ms + 50)
        tv.compose.waitForIdle()
    }

    private fun press() = tv.compose.runOnUiThread { quiet.pressed() }

    @Test
    fun `it is quiet once no key was pressed for two seconds`() {
        show()
        after(1_800)
        assertFalse(quiet.now.value)
        after(200)
        assertTrue(quiet.now.value)

        press()
        assertFalse(quiet.now.value)
        after(1_500)
        press()
        after(1_800)
        assertFalse(quiet.now.value, "counted from the last key")
        after(200)
        assertTrue(quiet.now.value)
    }

    @Test
    fun `while nobody counts, as under the player, it is not, and it is counted anew after that`() {
        show()
        after(2_100)
        counts = false
        after(5_000)
        assertFalse(quiet.now.value)

        counts = true
        after(1_800)
        assertFalse(quiet.now.value)
        after(200)
        assertTrue(quiet.now.value)
    }

    @Test
    fun `what was asked for may come at once, until another key`() {
        show()
        press()
        tv.compose.runOnUiThread { quiet.expected() }
        assertTrue(quiet.now.value)
        after(5_000)
        assertTrue(quiet.now.value)
        press()
        assertFalse(quiet.now.value)
    }

    @Test
    fun `nor is it while somebody reads a code or speaks, nor over a page that has the whole screen`() {
        show()
        after(2_100)
        reads = true
        after(5_000)
        assertFalse(quiet.now.value)
        whole = true
        after(100)
        reads = false
        after(5_000)
        assertFalse(quiet.now.value)

        whole = false
        after(1_800)
        assertFalse(quiet.now.value)
        after(200)
        assertTrue(quiet.now.value)
    }
}
