package io.github.andrianleah.cathode.casting

import android.app.Notification
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import io.github.andrianleah.cathode.MainActivity
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(application = TestHost::class)
class CastingServiceTest {
    private val app = ApplicationProvider.getApplicationContext<TestHost>()
    private val service = Robolectric.buildService(CastingService::class.java)
    private val android = shadowOf(service.get())
    private val notification: Notification get() = android.lastForegroundNotification

    private fun settle() = shadowOf(Looper.getMainLooper()).idle()
    private fun started(): Intent? = shadowOf(app).nextStartedService
    private fun title() = notification.extras.getCharSequence(Notification.EXTRA_TITLE).toString()

    @Test
    fun `it starts only when a cast is to open Cathode`() {
        app.waking.value = false
        CastingService.start(app)
        assertNull(started())

        app.waking.value = true
        CastingService.start(app)
        assertEquals(CastingService::class.java.name, started()!!.component!!.className)
    }

    @Test
    fun `it is no crash when Android does not let it start`() {
        for (reason in listOf(IllegalStateException("in the background"), SecurityException("not this kind"))) {
            app.refuses = reason
            CastingService.start(app)
        }
        assertNull(started())
        assertFalse(ShadowLog.getLogs().any { it.tag == "CathodeCasting" && "background" in it.msg })
    }

    @Test
    fun `it is in the foreground from the start, as a connected device, and comes back by itself`() {
        assertEquals(Service.START_STICKY, service.create().get().onStartCommand(null, 0, 1))
        assertEquals(ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE, service.get().foregroundServiceType)
        settle()
        assertFalse(android.isStoppedBySelf)
    }

    @Test
    fun `it stops once a cast is no longer to open Cathode`() {
        service.create()
        app.waking.value = false
        settle()
        assertTrue(android.isStoppedBySelf)
    }

    @Test
    fun `started again for nothing, it stops at once`() {
        app.waking.value = false
        service.create()
        settle()
        assertNotNull(android.lastForegroundNotification) // Android wants one of each that it has started.
        assertTrue(android.isStoppedBySelf)
    }

    @Test
    fun `brought back while Android lets nothing into the foreground, it goes`() {
        android.setThrowInStartForeground(IllegalStateException("in the background"))
        service.create()
        settle()
        assertTrue(android.isStoppedBySelf)
    }

    @Test
    fun `its notification makes no sound, stays low, and opens Cathode`() {
        service.create()
        val channel = app.getSystemService(NotificationManager::class.java).getNotificationChannel(notification.channelId)
        assertEquals(NotificationManager.IMPORTANCE_LOW, channel.importance)
        assertFalse(channel.canShowBadge())
        assertTrue(notification.flags and Notification.FLAG_ONGOING_EVENT != 0)

        notification.contentIntent.send()
        settle()
        val opened = shadowOf(app).nextStartedActivity
        assertEquals(MainActivity::class.java.name, opened.component!!.className)
        // As the TV's launcher opens it: Android would otherwise put second pages over those that are there.
        assertEquals(setOf(Intent.CATEGORY_LEANBACK_LAUNCHER), opened.categories)
        assertTrue(shadowOf(notification.contentIntent).isImmutable)
    }

    @Test
    fun `it speaks as Cathode does, and changes with it`() {
        service.create()
        settle()
        val english = title()
        val channel = notification.channelId
        fun name() = app.getSystemService(NotificationManager::class.java).getNotificationChannel(channel).name.toString()
        assertEquals("Casting", name())

        app.spoken.value = Locale.forLanguageTag("it")
        settle()
        assertNotEquals(english, title())
        assertEquals("Trasmissione", name())
    }
}
