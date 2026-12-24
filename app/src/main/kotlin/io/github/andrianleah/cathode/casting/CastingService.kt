package io.github.andrianleah.cathode.casting

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import io.github.andrianleah.cathode.MainActivity
import io.github.andrianleah.cathode.R
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Locale

/** What the application has for [CastingService]. */
interface CastingHost {
    /** Whether a cast is to open Cathode while the TV shows something else. */
    val waking: StateFlow<Boolean>

    /** What Cathode speaks. */
    val spoken: StateFlow<Locale>
}

/**
 * Keeps Cathode running while a cast is to open it: Android would otherwise end it soon after it has left the front, and
 * nobody would hear the phone. It does no more than be there; who listens is EngineCasting.
 */
class CastingService : Service() {
    private val host get() = application as CastingHost
    private val scope = MainScope()

    override fun onCreate() {
        super.onCreate()
        // At once, wanted or not: Android ends an app whose service it has started for the foreground and is not there.
        if (!show(host.spoken.value)) return stopSelf()
        scope.launch { host.spoken.drop(1).collect(::show) }
        scope.launch {
            host.waking.first { !it }
            stopSelf()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int) = START_STICKY

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    /** Goes to the foreground, with its notification in [locale]. False when Android does not let it, as after it had ended Cathode. */
    private fun show(locale: Locale): Boolean = isLetThrough {
        val words = createConfigurationContext(Configuration(resources.configuration).apply { setLocale(locale) })
        // Not lower: Android would add a notification of its own for a service whose own one it does not show.
        val channel = NotificationChannel(CHANNEL, words.getString(R.string.casting_name), NotificationManager.IMPORTANCE_LOW)
        channel.setShowBadge(false)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        val cathode = Intent(this, MainActivity::class.java).setAction(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.delta_notification)
            .setContentTitle(words.getString(R.string.casting_waiting))
            .setContentIntent(PendingIntent.getActivity(this, 0, cathode, PendingIntent.FLAG_IMMUTABLE))
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setOngoing(true)
            .setSilent(true)
            .build()
        ServiceCompat.startForeground(this, NOTIFICATION, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
    }

    companion object {
        private const val CHANNEL = "casting"
        private const val NOTIFICATION = 1

        /** Starts it if a cast is to open Cathode; it stops by itself. Android may refuse: then it starts the next time. */
        fun start(context: Context) {
            if (!(context.applicationContext as CastingHost).waking.value) return
            isLetThrough { ContextCompat.startForegroundService(context, Intent(context, CastingService::class.java)) }
        }

        /** Android says no with one of these, or with one that is made of them. */
        private fun isLetThrough(start: () -> Unit): Boolean = try {
            start()
            true
        } catch (e: IllegalStateException) {
            refused(e)
        } catch (e: SecurityException) {
            refused(e)
        }

        private fun refused(e: RuntimeException): Boolean {
            Log.w("CathodeCasting", "Android does not let the service run now: ${e.javaClass.simpleName}")
            return false
        }
    }
}
