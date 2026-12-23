package io.github.andrianleah.cathode

import android.app.Activity
import android.content.ComponentName
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import kotlin.reflect.KClass
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class RemoteTest {
    /** What changes for Android as a remote connects, or goes to sleep: it is a keyboard. */
    private val ofRemote = ActivityInfo.CONFIG_KEYBOARD or ActivityInfo.CONFIG_KEYBOARD_HIDDEN or ActivityInfo.CONFIG_NAVIGATION

    private fun heard(activity: KClass<out Activity>): Int {
        val context = RuntimeEnvironment.getApplication()
        return context.packageManager.getActivityInfo(ComponentName(context, activity.java), PackageManager.GET_META_DATA).configChanges
    }

    @Test
    fun `a remote that connects does not start the page or the video again`() {
        assertEquals(ofRemote, heard(MainActivity::class) and ofRemote)
        assertEquals(ofRemote, heard(PlaybackActivity::class) and ofRemote)
    }
}
