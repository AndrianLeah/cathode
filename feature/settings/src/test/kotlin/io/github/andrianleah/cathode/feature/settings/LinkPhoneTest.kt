package io.github.andrianleah.cathode.feature.settings

import android.util.Log
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.model.Linking
import io.github.andrianleah.cathode.core.navigation.LocalQuiet
import io.github.andrianleah.cathode.core.navigation.Quiet
import io.github.andrianleah.cathode.core.testing.FakeCasting
import io.github.andrianleah.cathode.core.testing.TvRule
import io.github.andrianleah.cathode.core.testing.assertNear
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Link a phone, the fifth row. The places are those of the drawings 02 to 07 of casting and updates, in their px. */
@RunWith(RobolectricTestRunner::class)
class LinkPhoneTest {
    @get:Rule val tv = TvRule()

    private lateinit var casting: FakeCasting
    private var there by mutableStateOf(true)

    private val quiet = Quiet()

    private val forNothingLinked =
        listOf("Cast from your phone to this TV. You enter a code on the phone once; from then on it finds Cathode from any network.")
    private val forLinked = listOf("A phone can cast to this TV. Press OK to link another, or to unlink them all.")
    private val steps = listOf(
        "Cast from any network", "1", "Open the video app on your phone",
        "2", "In its settings, choose “Watch on TV”, then “Enter TV code”", "3", "Enter this code",
    )
    private val waiting = listOf(CODE, "Waiting for your phone")

    /** The page with the focus on the row. */
    private fun show(linked: Boolean = false) {
        tv.compose.mainClock.autoAdvance = false // What waits turns for ever.
        casting = FakeCasting(linked)
        tv.show {
            CathodeTheme {
                LaunchedEffect(Unit) { quiet.count() }
                CompositionLocalProvider(LocalQuiet provides quiet) { if (there) Page(casting = casting) }
                Box(Modifier.size(1.dp).testTag("elsewhere").focusable())
            }
        }
        tv.settle()
        press(Key.DirectionDown, times = 4)
        assertRow(linked)
    }

    private fun press(key: Key, times: Int = 1) {
        repeat(times) {
            tv.press(key)
            tv.compose.mainClock.advanceTimeBy(100)
        }
        tv.settle()
    }

    private fun back() {
        tv.back()
        tv.settle()
    }

    private fun comes(what: Linking) {
        casting.links.tryEmit(what)
        tv.settle()
    }

    /** From OK on the row to the code. */
    private fun showCode() {
        press(Key.DirectionCenter)
        comes(Linking.Code(CODE))
        assertEquals("Done", tv.focused())
    }

    private fun assertRow(linked: Boolean) = assertEquals(if (linked) "Link a phone, Linked" else "Link a phone", tv.focused())

    /** The row has the focus, nobody asks for a code any more, and the pane says what it does at rest. */
    private fun assertAtRest(linked: Boolean) {
        assertRow(linked)
        assertEquals(0, casting.waiting)
        assertEquals(if (linked) forLinked else forNothingLinked, tv.beside())
    }

    /** What is in a part of a part of the page is up to three steps of 255 from its colour. */
    private fun drawn(within: Rect, color: Color = SysColor.onSurface) = tv.drawn(within) { drawn ->
        listOf(drawn.red - color.red, drawn.green - color.green, drawn.blue - color.blue).all { abs(it) < 0.02f }
    }

    /** What is behind the row, in its corner: deep red while the focus is beside it. */
    private fun behindRow() = tv.colorAt(tv.bounds("row Link").topLeft + Offset(400f, 10f))

    @Test
    fun `the row says whether a phone is linked, and beside it stands what linking is for, or what OK brings`() {
        show()
        assertAtRest(linked = false)
        tv.compose.runOnUiThread { casting.linked.value = true }
        tv.settle()
        assertAtRest(linked = true)
        assertEquals(0, casting.asked)
    }

    @Test
    fun `OK asks for a code, and until it comes the row keeps the focus, and a shape turns in its place`() {
        show()
        press(Key.DirectionCenter)
        assertEquals(1, casting.waiting)
        assertRow(linked = false)
        assertEquals(steps, tv.beside())
        assertEquals(Rect(1200f, 540f, 1296f, 636f), tv.bounds("loading"))
        assertEquals(SysColor.inverseSurface, behindRow())
        assertNear(Rect(1138f, 165f, 1680f, 209f), drawn(Rect(1100f, 140f, 1900f, 225f)), 3f)
    }

    @Test
    fun `Right does the same, and to ask again while it is on its way asks for nothing more`() {
        show()
        press(Key.DirectionRight)
        assertEquals(1, casting.waiting)
        tv.hold(Key.DirectionRight, 1_000)
        press(Key.DirectionCenter)
        assertRow(linked = false)
        assertEquals(1, casting.asked)
    }

    @Test
    fun `the code takes the focus to Done, and all of it is where it is drawn`() {
        show()
        showCode()
        assertEquals(steps + waiting + "Done", tv.beside())
        assertNear(Rect(1201f, 563f, 1772f, 613f), drawn(Rect(1190f, 540f, 1900f, 640f)), 3f)
        assertEquals(Rect(1136f, 664f, 1232f, 760f), tv.bounds("loading"))
        assertNear(Rect(1249f, 700f, 1571f, 729f), drawn(Rect(1240f, 664f, 1900f, 760f), SysColor.onSurfaceVariant), 3f)
        assertNear(Rect(1136f, 792f, 1273f, 872f), drawn(Rect(1100f, 780f, 1900f, 900f), SysColor.inverseSurface), 2f)
        assertEquals(SysColor.primaryContainer, behindRow())
    }

    @Test
    fun `Done is for whoever has entered it, though the phone has not come`() {
        show()
        showCode()
        press(Key.DirectionCenter)
        assertTrue(casting.linked.value)
        assertAtRest(linked = true)
    }

    @Test
    fun `when the phone comes the pane says so by itself`() {
        show()
        showCode()
        comes(Linking.Linked)
        assertEquals(listOf("Your phone is linked", "Tap the cast icon on the phone, then choose this TV.", "Done"), tv.beside())
        assertEquals("Done", tv.focused())
        assertNear(Rect(1136f, 320f, 1273f, 400f), drawn(Rect(1100f, 300f, 1900f, 420f), SysColor.inverseSurface), 2f)
        press(Key.DirectionCenter)
        assertAtRest(linked = true)
    }

    @Test
    fun `when no code comes it says so, and Try again asks again from the row`() {
        show()
        press(Key.DirectionCenter)
        casting.fail()
        assertEquals(listOf("No code came", "Check the TV's connection.", "Try again"), tv.beside())
        assertEquals("Try again", tv.focused())
        assertNear(Rect(1136f, 320f, 1328f, 400f), drawn(Rect(1100f, 300f, 1900f, 420f), SysColor.inverseSurface), 2f)

        press(Key.DirectionCenter)
        assertEquals(2, casting.asked)
        assertEquals(1, casting.waiting)
        assertRow(linked = false)
        assertEquals(steps, tv.beside())
        comes(Linking.Code(CODE))
        assertEquals("Done", tv.focused())
    }

    @Test
    fun `Back and Left return to the row, which ends the asking and links nothing`() {
        show()
        for (leave in listOf({ back() }, { press(Key.DirectionLeft) })) {
            showCode()
            leave()
            assertAtRest(linked = false)
            press(Key.DirectionCenter)
            casting.fail()
            tv.settle()
            leave()
            assertAtRest(linked = false)
        }
        assertFalse(casting.linked.value)
        assertFalse(tv.left)
    }

    @Test
    fun `Back ends it while the code is still on its way, too, and the next one is the page's`() {
        show()
        press(Key.DirectionCenter)
        back()
        assertAtRest(linked = false)
        assertFalse(tv.left)
        back()
        assertTrue(tv.left)
    }

    @Test
    fun `up and down do not leave a code that is there`() {
        show()
        showCode()
        press(Key.DirectionDown)
        press(Key.DirectionUp)
        press(Key.DirectionRight)
        assertEquals("Done", tv.focused())
        assertEquals(1, casting.waiting)
    }

    @Test
    fun `leaving the row while a code is on its way asks for it no more, and one that comes takes no focus`() {
        show()
        press(Key.DirectionCenter)
        press(Key.DirectionDown)
        assertEquals(0, casting.waiting)
        comes(Linking.Code(CODE))
        assertEquals("Wake up for a cast", tv.focused())
        press(Key.DirectionUp)
        assertAtRest(linked = false)

        press(Key.DirectionCenter)
        tv.compose.onNodeWithTag("elsewhere").requestFocus() // As on the rail.
        tv.settle()
        assertEquals(0, casting.waiting)
        comes(Linking.Code(CODE))
        tv.compose.onNodeWithTag("elsewhere").assertIsFocused()
    }

    @Test
    fun `a code that comes with the very step away from the row takes no focus either`() {
        show()
        press(Key.DirectionCenter)
        casting.links.tryEmit(Linking.Code(CODE))
        tv.press(Key.DirectionDown)
        tv.settle()
        assertEquals("Wake up for a cast", tv.focused())
        assertEquals(0, casting.waiting)
    }

    @Test
    fun `a code that is there stays under what comes over the page, and a phone that comes meanwhile takes no focus`() {
        show()
        showCode()
        tv.compose.onNodeWithTag("elsewhere").requestFocus() // As a question over the page.
        tv.settle()
        assertEquals(1, casting.waiting)
        assertEquals(steps + waiting + "Done", tv.beside())
        comes(Linking.Linked)
        tv.compose.onNodeWithTag("elsewhere").assertIsFocused()
        assertEquals("Your phone is linked", tv.beside().first())
    }

    @Test
    fun `nothing comes over a code by itself, however long the phone takes`() {
        fun isQuietAfter(ms: Long): Boolean {
            tv.compose.mainClock.advanceTimeBy(ms)
            return quiet.now.value
        }
        show()
        assertTrue(isQuietAfter(3_000))
        showCode()
        assertFalse(isQuietAfter(60_000))
        back()
        assertTrue(isQuietAfter(3_000))
    }

    @Test
    fun `with one linked the code is for another, and beside Done all can be unlinked`() {
        show(linked = true)
        showCode()
        assertEquals(steps + waiting + "Done" + "Unlink all phones", tv.beside())
        assertNear(Rect(1322f, 818f, 1541f, 847f), drawn(Rect(1290f, 792f, 1900f, 872f)), 4f)
        press(Key.DirectionRight)
        assertEquals("Unlink all phones", tv.focused())
        press(Key.DirectionCenter)
        assertEquals(1, casting.unlinked)
        assertAtRest(linked = false)
    }

    @Test
    fun `the first phone brings no Unlink as it comes`() {
        show()
        showCode()
        tv.compose.runOnUiThread { casting.linked.value = true }
        assertEquals("Done", tv.beside().last())
    }

    @Test
    fun `leaving the page ends the asking`() {
        show()
        showCode()
        there = false
        tv.settle()
        assertEquals(0, casting.waiting)
    }

    @Test
    fun `it opens on the row, asking for nothing, after the app had to stop`() {
        show()
        press(Key.DirectionCenter)
        casting.fail()
        tv.settle()
        assertEquals("Try again", tv.focused())
        tv.compose.mainClock.autoAdvance = true // Nothing turns any more.
        tv.restore()
        assertAtRest(linked = false)
        assertEquals(1, casting.asked)
    }

    @Test
    fun `the log says only what kind of error there was`() {
        show()
        press(Key.DirectionCenter)
        casting.fail()
        tv.settle()
        val told = ShadowLog.getLogs().filter { it.type >= Log.WARN && it.tag == "CathodeSettings" }
        assertEquals(listOf("There is no code to link a phone with: IllegalStateException"), told.map { it.msg })
        assertEquals(listOf(null), told.map { it.throwable })
    }

    private companion object {
        const val CODE = "482 917 306 554"
    }
}
