package io.github.andrianleah.cathode.core.designsystem.component

import android.app.Application
import android.content.ComponentCallbacks2
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.requestFocus
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.testing.CountedResources
import io.github.andrianleah.cathode.core.testing.RailSamples
import io.github.andrianleah.cathode.core.testing.TvRule
import io.github.andrianleah.cathode.core.testing.assertNear
import io.github.andrianleah.cathode.core.testing.isOneToRead
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** With drawing 38's items, in px of the drawings. */
@RunWith(RobolectricTestRunner::class)
class RailTest {
    @get:Rule val tv = TvRule()

    private val home = 2
    private val homeSlot = Rect(0f, 250f, 512f, 358f)

    private var open by mutableStateOf(false)
    private val picked = mutableListOf<Int>()

    private fun show(open: Boolean, items: List<RailItem> = RailSamples.english, page: Color = Color.Black, chosen: Int = home) {
        this.open = open
        tv.show {
            CathodeTheme {
                Box(Modifier.fillMaxSize().background(page).focusable().testTag("page"))
                Rail(items, chosen, this.open, onSelect = { picked += it })
            }
        }
    }

    @Test
    fun `opening reads no icon from the app's file again, though Android has taken memory back since`() {
        lateinit var resources: CountedResources
        lateinit var app: Context
        tv.show {
            app = LocalContext.current.applicationContext
            resources = LocalResources.current.let { remember { CountedResources(it) } }
            CompositionLocalProvider(LocalResources provides resources) {
                CathodeTheme { Rail(RailSamples.english, home, open, onSelect = {}) }
            }
        }
        tv.compose.waitForIdle()
        val before = resources.read
        assertTrue(before > 0)

        tv.compose.runOnIdle {
            (app as Application).onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_BACKGROUND)
            open = true
        }
        tv.compose.waitForIdle()

        assertEquals(before, resources.read)
    }

    private val account = Rect(0f, 40f, 512f, 146f)
    private fun mayas(color: Color) = color == avatarColor("Maya")

    @Test
    fun `whoever is signed in has their picture where the others have an icon`() {
        show(open = false, RailSamples.signedIn)
        assertNear(Rect(48f, 64f, 112f, 128f), tv.drawn(account, ::mayas))

        open = true
        assertNear(Rect(48f, 64f, 112f, 128f), tv.drawn(account, ::mayas))
        assertEquals(128f, tv.bounds("label", inside = "rail item 0").left)
        tv.press(Key.DirectionUp, times = home)
        assertNear(Rect(24f, 48f, 241f, 144f), tv.drawn(account) { it == SysColor.inverseSurface }, 3f)
        tv.savePicture("03-home-rail-open-on-your-account")
    }

    @Test
    fun `while Accounts is open their picture is a square, closed in a frame and open in the deep red pill`() {
        show(open = false, RailSamples.signedIn, chosen = 0)
        assertNear(Rect(48f, 64f, 112f, 128f), tv.drawn(account, ::mayas))
        assertTrue(mayas(tv.colorAt(Offset(55f, 71f))), "a square")
        assertNear(Rect(36f, 52f, 124f, 140f), tv.drawn(account) { it == SysColor.primaryContainer })
        assertEquals(SysColor.primaryContainer, tv.colorAt(Offset(39f, 96f)))
        assertEquals(Color.Black, tv.colorAt(Offset(45f, 96f)))
        assertEquals(Color.Black, tv.colorAt(Offset(130f, 96f))) // No pill.

        open = true
        tv.press(Key.DirectionDown)
        assertNear(Rect(24f, 48f, 241f, 144f), tv.drawn(account) { it == SysColor.primaryContainer }, 3f)
        assertEquals(SysColor.primaryContainer, tv.colorAt(Offset(45f, 96f)))
        assertTrue(mayas(tv.colorAt(Offset(55f, 71f))), "still a square")
    }

    @Test
    fun `for a service that reads the screen each item is one thing, with its name`() {
        show(open = false)
        repeat(RailSamples.english.size) { item ->
            assertTrue(tv.isOneToRead("rail item $item"))
            tv.compose.onNodeWithTag("rail item $item").assertContentDescriptionEquals(RailSamples.english[item].label)
        }
    }

    private fun assertFocused(item: Int) = tv.compose.onNodeWithTag("rail item $item").assertIsFocused().let { }

    @Test
    fun `closed, it is a column of icons, with the chosen one filled on deep red`() {
        show(open = false)
        RailSamples.english.indices.forEach { item ->
            val top = 48f + 104f * item
            val slot = tv.bounds("rail item $item")
            assertEquals(listOf(24f, top, top + 96f), listOf(slot.left, slot.top, slot.bottom))
            assertEquals(Rect(56f, top + 24f, 104f, top + 72f), tv.bounds("icon", inside = "rail item $item"))
        }
        val screen = Rect(0f, 0f, 1920f, 1080f)
        assertNear(Rect(24f, 272f, 136f, 336f), tv.drawn(screen) { it == SysColor.primaryContainer })
        val insideHome = Rect(70f, 292f, 90f, 300f)
        assertEquals(insideHome, tv.drawn(insideHome) { it == SysColor.onPrimaryContainer })
        assertTrue(runCatching { tv.drawn(screen.copy(left = 137f)) { it != Color.Black } }.isFailure)
    }

    @Test
    fun `closed, no key takes the focus into it`() {
        show(open = false)
        tv.compose.onNodeWithTag("page").requestFocus()
        listOf(Key.DirectionLeft, Key.DirectionUp, Key.DirectionDown, Key.DirectionRight).forEach { tv.press(it) }
        tv.compose.onNodeWithTag("page").assertIsFocused()
    }

    @Test
    fun `open, the focus is a white pill around the icon and its label, on the chosen section first`() {
        show(open = true)

        assertFocused(home)
        assertNear(Rect(24f, 256f, 249f, 352f), tv.drawn(homeSlot) { it == SysColor.inverseSurface })
        assertEquals(128f, tv.bounds("label", inside = "rail item 3").left)
        assertEquals(Rect(56f, 280f, 104f, 328f), tv.bounds("icon", inside = "rail item $home"))
    }

    @Test
    fun `the chosen section stays deep red while the focus is on another`() {
        show(open = true)
        tv.press(Key.DirectionDown)

        assertFocused(3)
        assertNear(Rect(24f, 256f, 249f, 352f), tv.drawn(homeSlot) { it == SysColor.primaryContainer })
        val white = tv.drawn(Rect(0f, 354f, 512f, 462f)) { it == SysColor.inverseSurface }
        assertNear(Rect(24f, 360f, white.right, 456f), white)
    }

    @Test
    fun `the focus stops at its ends, and OK picks`() {
        show(open = true)
        tv.press(Key.DirectionUp, times = 5)
        assertFocused(0)
        tv.press(Key.DirectionDown, times = 9)
        assertFocused(6)

        tv.press(Key.DirectionCenter)

        assertEquals(listOf(6), picked)
    }

    @Test
    fun `its black fades into the scrim over the page`() {
        show(open = true, page = Color.White)
        assertShade(0f, x = 4f)
        assertShade(0f, x = 508f)
        assertShade(0.12f * 0.4f, x = 512f + 160f)
        assertShade(0.12f, x = 512f + 330f)
        assertShade(0.12f, x = 1910f)

        open = false
        assertShade(1f, x = 4f)
        assertShade(1f, x = 1910f)
    }

    private fun assertShade(expected: Float, x: Float) {
        val pixel = Rect(x, 1000f, x + 1f, 1001f)
        val near = runCatching { tv.drawn(pixel) { abs(it.red - expected) < 0.01f && it.red == it.blue } }
        assertTrue(near.isSuccess, "Not $expected at $x")
    }

    @Test
    fun `the longest German labels fit on one line`() {
        show(open = true, RailSamples.german)
        RailSamples.german.indices.forEach { item ->
            tv.press(if (item == 0) Key.DirectionUp else Key.DirectionDown, times = if (item == 0) home else 1)
            assertFocused(item)
            assertTrue(tv.bounds("rail item $item").right <= 512f)
            assertEquals(44f, tv.bounds("label", inside = "rail item $item").height)
        }
    }
}
