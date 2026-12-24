package io.github.andrianleah.cathode

import android.app.Application
import android.content.ComponentName
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import androidx.test.core.app.ApplicationProvider
import io.github.andrianleah.cathode.casting.CastingService
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What casting needs of Android, in the manifest as it is once the engine's libraries are merged in. */
@RunWith(RobolectricTestRunner::class)
class ManifestTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()

    @Test
    fun `it has the permissions that a cast from behind needs`() {
        val asked = app.packageManager.getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS).requestedPermissions.orEmpty().toSet()
        val needed = setOf(
            "RECEIVE_BOOT_COMPLETED", "FOREGROUND_SERVICE", "FOREGROUND_SERVICE_CONNECTED_DEVICE", "CHANGE_NETWORK_STATE", "SYSTEM_ALERT_WINDOW",
        ).map { "android.permission.$it" }.toSet()
        assertEquals(emptySet(), needed - asked)
    }

    @Test
    fun `the service is a connected device's, and Cathode's alone`() {
        val service = app.packageManager.getServiceInfo(ComponentName(app, CastingService::class.java), 0)
        assertEquals(ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE, service.foregroundServiceType)
        assertFalse(service.exported)
    }

    @Test
    fun `a second cast finds the player that the first has opened`() {
        val player = app.packageManager.getActivityInfo(ComponentName(app, PlaybackActivity::class.java), 0)
        assertEquals(ActivityInfo.LAUNCH_SINGLE_TOP, player.launchMode)
        assertTrue(!player.exported)
    }

    @Test
    fun `a task that a cast began with the player is the pages' as soon as they come`() {
        val player = app.packageManager.getActivityInfo(ComponentName(app, PlaybackActivity::class.java), 0)
        // Without it Android takes whatever opens the player from there for that task's own icon, and opens nothing.
        assertTrue(player.flags and ActivityInfo.FLAG_RELINQUISH_TASK_IDENTITY != 0)
    }
}
