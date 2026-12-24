package io.github.andrianleah.cathode.feature.settings

import android.app.Application
import android.app.NotificationManager
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.onNodeWithTag
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.model.WakePermission
import io.github.andrianleah.cathode.core.testing.FakeCasting
import io.github.andrianleah.cathode.core.testing.FakeScreen
import io.github.andrianleah.cathode.core.testing.TvRule
import io.github.andrianleah.cathode.core.testing.assertNear
import io.github.andrianleah.cathode.core.testing.isAbout
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Wake up for a cast, the sixth row. The places are those of drawing 30, in its px. */
@RunWith(RobolectricTestRunner::class)
class WakeUpTest {
    @get:Rule val tv = TvRule()

    private lateinit var casting: FakeCasting
    private val screen = FakeScreen()

    private val can = "A cast can start Cathode while the TV shows something\u00A0else."
    private val does = "A cast starts Cathode while the TV shows something\u00A0else."
    private val notification = "While this is on, a small notification says that Cathode is listening."
    private val asks = listOf(
        "Start Cathode with a cast",
        "A cast can start Cathode while the TV shows something\u00A0else. Android asks you to allow it: in the TV's settings, turn on " +
            "Cathode under “Display over other apps”, then press Back.",
        notification,
        "Without it, casting works while Cathode is open.",
        "Open the TV's settings", "Not now",
    )

    /** The page with the focus on the row. */
    private fun show(linked: Boolean = true, wakes: Boolean = false, permission: WakePermission = WakePermission.Granted) {
        casting = FakeCasting(linked, wakes, permission)
        tv.show { CompositionLocalProvider(LocalLifecycleOwner provides screen) { CathodeTheme { Page(casting = casting) } } }
        tv.settle()
        tv.press(Key.DirectionDown, times = 5)
        assertEquals(ROW, tv.focused())
    }

    private fun press(key: Key) {
        tv.press(key)
        tv.settle()
    }

    /** To the TV's settings, where Android may answer otherwise from now on, and back. */
    private fun comeBack(with: WakePermission) {
        tv.compose.runOnUiThread { screen.leave() }
        casting.permission = with
        tv.compose.runOnUiThread { screen.comeBack() }
        tv.settle()
    }

    private fun assertSwitch(on: Boolean) =
        tv.compose.onNodeWithTag("row Wake").run { if (on) assertIsOn() else assertIsOff() }.let { }

    @Test
    fun `with no phone linked it says so, and OK goes to where one is`() {
        show(linked = false)
        assertEquals(listOf(can, "Link a phone first."), tv.beside())
        press(Key.DirectionRight)
        assertEquals(ROW, tv.focused())
        press(Key.DirectionCenter)
        assertEquals("Link a phone", tv.focused())
        assertTrue(tv.beside().single().startsWith("Cast from your phone"))
        assertFalse(casting.wakes.value)
        assertEquals(0, casting.asked)
    }

    @Test
    fun `allowed, OK turns it on and off, and beside it stands what that does`() {
        show()
        assertSwitch(on = false)
        assertEquals(listOf(can, notification), tv.beside())
        press(Key.DirectionCenter)
        assertTrue(casting.wakes.value)
        assertSwitch(on = true)
        assertEquals(listOf(does, notification), tv.beside())
        press(Key.DirectionRight)
        press(Key.DirectionCenter)
        assertFalse(casting.wakes.value)
        assertSwitch(on = false)
        assertEquals(ROW, tv.focused())
    }

    private fun notifications(on: Boolean) = ApplicationProvider.getApplicationContext<Application>()
        .getSystemService(NotificationManager::class.java).let { shadowOf(it).setNotificationsEnabled(on) }

    @Test
    fun `where Android shows no notification of Cathode's, none is promised`() {
        notifications(on = false) // As from Android 13 on.
        show()
        assertEquals(listOf(can), tv.beside())
        press(Key.DirectionCenter)
        assertEquals(listOf(does), tv.beside())
        press(Key.DirectionCenter)

        comeBack(with = WakePermission.Missing)
        assertEquals(asks - notification, tv.beside())
        notifications(on = true)
        comeBack(with = WakePermission.Missing)
        assertEquals(asks, tv.beside())
    }

    @Test
    fun `not allowed yet, it says what to allow, and OK and Right go to what opens the TV's settings`() {
        show(permission = WakePermission.Missing)
        assertEquals(asks, tv.beside())
        for (key in listOf(Key.DirectionCenter, Key.DirectionRight)) {
            press(key)
            assertEquals("Open the TV's settings", tv.focused())
            assertNear(
                Rect(1136f, 592f, 1510f, 672f), tv.drawn(Rect(1100f, 570f, 1540f, 700f)) { it.isAbout(SysColor.inverseSurface) }, 5f,
            )
            assertEquals(SysColor.primaryContainer, tv.colorAt(tv.bounds("row Wake").topLeft + Offset(400f, 10f)))
            tv.back()
            assertEquals(ROW, tv.focused())
        }
        assertFalse(tv.left)
        assertFalse(casting.wakes.value)
        assertEquals(0, casting.settingsOpened)
    }

    @Test
    fun `Not now leaves it off`() {
        show(permission = WakePermission.Missing)
        press(Key.DirectionCenter)
        press(Key.DirectionRight)
        assertEquals("Not now", tv.focused())
        press(Key.DirectionCenter)
        assertEquals(ROW, tv.focused())
        assertSwitch(on = false)
        comeBack(with = WakePermission.Granted)
        assertFalse(casting.wakes.value)
    }

    @Test
    fun `back from the TV's settings with the permission given it is on, and the row has the focus`() {
        show(permission = WakePermission.Missing)
        press(Key.DirectionCenter)
        press(Key.DirectionCenter)
        assertEquals(1, casting.settingsOpened)
        assertFalse(casting.wakes.value)
        comeBack(with = WakePermission.Granted)
        assertTrue(casting.wakes.value)
        assertSwitch(on = true)
        assertEquals(ROW, tv.focused())
        assertEquals(listOf(does, notification), tv.beside())
    }

    @Test
    fun `it is on also when Android had to stop the app meanwhile`() {
        show(permission = WakePermission.Missing)
        press(Key.DirectionCenter)
        press(Key.DirectionCenter)
        casting.permission = WakePermission.Granted
        tv.restore()
        tv.settle()
        assertTrue(casting.wakes.value)
        assertSwitch(on = true)
        assertEquals(ROW, tv.focused())
    }

    @Test
    fun `without the permission nothing changes`() {
        show(permission = WakePermission.Missing)
        press(Key.DirectionCenter)
        press(Key.DirectionCenter)
        comeBack(with = WakePermission.Missing)
        assertSwitch(on = false)
        assertFalse(casting.wakes.value)
        assertEquals("Open the TV's settings", tv.focused())
        assertEquals(asks, tv.beside())

        // Given at another time, with the row left since, it turns nothing on by itself.
        tv.back()
        comeBack(with = WakePermission.Granted)
        assertFalse(casting.wakes.value)
        assertEquals(listOf(can, notification), tv.beside())
    }

    @Test
    fun `Android's old answer, which it may give for a moment, does not count`() {
        show(permission = WakePermission.Missing)
        press(Key.DirectionCenter)
        press(Key.DirectionCenter)
        tv.compose.mainClock.autoAdvance = false
        tv.compose.runOnUiThread { screen.leave() }
        tv.compose.runOnUiThread { screen.comeBack() }
        tv.compose.mainClock.advanceTimeBy(200)
        assertFalse(casting.wakes.value)
        casting.permission = WakePermission.Granted
        tv.compose.mainClock.advanceTimeBy(1_500)
        assertTrue(casting.wakes.value)
        assertEquals(ROW, tv.focused())
    }

    @Test
    fun `a permission that was taken away shows as off, wherever you are, and OK asks for it again`() {
        show(wakes = true)
        assertSwitch(on = true)
        tv.press(Key.DirectionDown)
        comeBack(with = WakePermission.Missing)
        assertSwitch(on = false)
        assertEquals("Updates, Version 1.0", tv.focused())
        tv.press(Key.DirectionUp)
        assertEquals(asks, tv.beside())
        press(Key.DirectionCenter)
        assertEquals("Open the TV's settings", tv.focused())
    }

    @Test
    fun `a TV that has nowhere to allow it says so, and OK does nothing`() {
        show(permission = WakePermission.Unavailable)
        val words = listOf("This TV has no setting that lets a cast start Cathode. Casting works while Cathode is open.")
        assertEquals(words, tv.beside())
        press(Key.DirectionCenter)
        press(Key.DirectionRight)
        assertEquals(ROW, tv.focused())
        assertSwitch(on = false)
        assertFalse(casting.wakes.value)

        tv.compose.runOnUiThread { casting.linked.value = false } // Nor would a phone help.
        assertEquals(words, tv.beside())
        press(Key.DirectionCenter)
        assertEquals(ROW, tv.focused())
    }

    private companion object {
        const val ROW = "Wake up for a cast"
    }
}
