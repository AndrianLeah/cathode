package io.github.andrianleah.cathode.core.engine

import android.app.AppOpsManager
import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.os.Process
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import io.github.andrianleah.cathode.core.model.WakePermission
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class AndroidOverlayTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val overlay = AndroidOverlay(app)

    /** The TV has a screen for it, which takes [scheme] or, without, no app's name. */
    private fun hasScreen(scheme: String?) {
        val screen = ComponentName("com.android.tv.settings", "Overlays")
        shadowOf(app.packageManager).run {
            addActivityIfNotPresent(screen)
            addIntentFilterForActivity(screen, IntentFilter(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                scheme?.let(::addDataScheme)
            })
        }
    }

    private fun opened(): Intent? = shadowOf(app).nextStartedActivity

    @Test
    fun `it is given, or missing, or there is nowhere to give it`() {
        assertEquals(WakePermission.Unavailable, overlay.now())
        overlay.openSettings()
        assertNull(opened())

        hasScreen("package")
        assertEquals(WakePermission.Missing, overlay.now())

        ShadowSettings.setCanDrawOverlays(true)
        assertEquals(WakePermission.Granted, overlay.now())
    }

    @Test
    fun `before Android 10 nobody has to give it`() = assertEquals(WakePermission.Granted, AndroidOverlay(app, android = 28).now())

    @Test
    fun `the TV's settings open at Cathode, or at the list of apps`() {
        hasScreen(null)
        overlay.openSettings()
        assertNull(opened()!!.data)

        hasScreen("package")
        overlay.openSettings()
        opened()!!.run {
            assertEquals("package:${app.packageName}", dataString)
            assertEquals(Intent.FLAG_ACTIVITY_NEW_TASK, flags)
        }
    }

    @Test
    fun `Android says when it changes`() = runTest(UnconfinedTestDispatcher()) {
        var told = 0
        backgroundScope.launch { overlay.changes.collect { told++ } }
        assertEquals(0, told)

        val operations = app.getSystemService(AppOpsManager::class.java)
        shadowOf(operations).setMode(AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW, Process.myUid(), app.packageName, AppOpsManager.MODE_ALLOWED)
        advanceTimeBy(2.seconds)

        assertEquals(2, told)
    }
}
