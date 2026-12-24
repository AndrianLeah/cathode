package io.github.andrianleah.cathode.core.engine

import android.app.Application
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.test.core.app.ApplicationProvider
import com.liskovsoft.sharedutils.prefs.GlobalPreferences
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.util.ReflectionHelpers
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The player's screen as the engine opens it. No media is asked for: the player itself starts with onStart. */
@RunWith(RobolectricTestRunner::class)
class EnginePlaybackTest {
    private class Screen : ComponentActivity() {
        val playback = EnginePlayback(this)
        var plays = false

        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            plays = playback.onCreate()
        }
    }

    private val gate = EnginePlayback.gate
    private val screen = Robolectric.buildActivity(Screen::class.java)
    private val comesOn get() = shadowOf(screen.get()).run { showWhenLocked && turnScreenOn }

    @BeforeTest
    fun `no player is open`() {
        GlobalPreferences.instance(ApplicationProvider.getApplicationContext<Application>())
        gate.onLeft(forGood = true)
    }

    @AfterTest
    fun leave() {
        screen.get().playback.onDestroy()
        gate.onLeft(forGood = true)
        forgetEngine()
    }

    private fun askedByPhone(id: String) {
        gate.onCommand()
        gate.onAsked(engineVideo(id))
        gate.onCommandDone()
    }

    @Test
    fun `with nothing to play it says so, and may go at once`() {
        screen.create()
        assertFalse(screen.get().plays) // It is destroyed at once, without a start.
    }

    @Test
    fun `the TV comes on for a cast`() {
        askedByPhone("a")
        screen.create()
        assertTrue(screen.get().plays)
        assertTrue(comesOn)
    }

    @Test
    fun `and for nothing else, in the same screen too`() {
        gate.onAsked(engineVideo("a"))
        screen.create()
        assertTrue(screen.get().plays)
        assertFalse(comesOn)

        askedByPhone("b")
        screen.get().playback.onNewIntent()
        assertTrue(comesOn)

        gate.onAsked(engineVideo("c"))
        screen.get().playback.onNewIntent()
        assertFalse(comesOn)
    }

    @Test
    fun `before Android 8_1 the window says it`() {
        ReflectionHelpers.setStaticField(android.os.Build.VERSION::class.java, "SDK_INT", 26)
        try {
            val window = screen.get().window
            val flags = WindowManager.LayoutParams::class.java.run {
                getField("FLAG_SHOW_WHEN_LOCKED").getInt(null) or getField("FLAG_TURN_SCREEN_ON").getInt(null)
            }
            screen.get().comeOn(true)
            assertEquals(flags, window.attributes.flags and flags)
            screen.get().comeOn(false)
            assertEquals(0, window.attributes.flags and flags)
        } finally {
            ReflectionHelpers.setStaticField(android.os.Build.VERSION::class.java, "SDK_INT", 30)
        }
    }
}
