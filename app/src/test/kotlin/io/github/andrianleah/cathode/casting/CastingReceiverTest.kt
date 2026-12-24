package io.github.andrianleah.cathode.casting

import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(application = TestHost::class)
class CastingReceiverTest {
    private val app = ApplicationProvider.getApplicationContext<TestHost>()

    private fun startedBy(action: String?): Boolean {
        CastingReceiver().onReceive(app, Intent(action))
        return shadowOf(app).nextStartedService != null
    }

    @Test
    fun `the service starts with the TV, and after an update`() {
        assertEquals(listOf(true, true), listOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED).map(::startedBy))

        app.waking.value = false
        assertEquals(listOf(false, false), listOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED).map(::startedBy))
    }

    @Test
    fun `and with nothing else`() = assertEquals(listOf(false, false), listOf(Intent.ACTION_VIEW, null).map(::startedBy))

    @Test
    fun `Android tells it of both`() {
        for (action in listOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED)) {
            val told = app.packageManager.queryBroadcastReceivers(Intent(action).setPackage(app.packageName), 0).map { it.activityInfo.name }
            assertEquals(listOf(CastingReceiver::class.java.name), told, action)
        }
    }
}
