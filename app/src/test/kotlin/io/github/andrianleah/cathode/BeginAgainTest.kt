package io.github.andrianleah.cathode

import android.app.Activity
import android.app.ActivityManager
import android.content.ComponentName
import android.content.Intent
import io.github.andrianleah.cathode.core.model.Channel
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowAppTask
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class BeginAgainTest {
    private val launch = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)

    private fun pages(intent: Intent, first: Boolean): Activity =
        Robolectric.buildActivity(Activity::class.java, intent).get().also { shadowOf(it).setIsTaskRoot(first) }

    /** At the bottom of the task that these pages came into is a [bottom]. */
    @Suppress("DEPRECATION") // taskId is not there before Android 10.
    private fun Activity.over(bottom: Class<*>) {
        val task = ShadowAppTask.newInstance()
        val info = ActivityManager.RecentTaskInfo().also {
            it.id = taskId
            it.baseActivity = ComponentName(this, bottom)
        }
        shadowOf(task).setTaskInfo(info)
        shadowOf(getSystemService(ActivityManager::class.java)).setAppTasks(listOf(task))
    }

    /** The player gives its task up to the pages: Android 8 to 12 then call these the first of it, and 15 and 16 do not. */
    @Test
    fun `over a player that a cast had opened, the pages begin the task again`() {
        for (first in listOf(true, false)) {
            val pages = pages(launch, first)
            pages.over(PlaybackActivity::class.java)

            assertTrue(pages.beginAgain())
            assertTrue(pages.isFinishing)
            val again = shadowOf(pages).nextStartedActivity
            assertTrue(again.filterEquals(launch))
            assertEquals(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK, again.flags)
        }
    }

    @Test
    fun `over other pages, or a video opened from them, they only go, and what you had left is there again`() {
        val pages = pages(launch, first = false)
        pages.over(MainActivity::class.java)

        assertTrue(pages.beginAgain())
        assertTrue(pages.isFinishing)
        assertNull(shadowOf(pages).nextStartedActivity)
    }

    @Test
    fun `the first of their task, or for a channel over a player that is closing, they stay`() {
        val channel = RuntimeEnvironment.getApplication().pageOf(Channel("a", "Polar Notes", "", null))
        for (pages in listOf(pages(launch, first = true), pages(channel, first = false))) {
            assertFalse(pages.beginAgain())
            assertFalse(pages.isFinishing)
            assertNull(shadowOf(pages).nextStartedActivity)
        }
    }
}
