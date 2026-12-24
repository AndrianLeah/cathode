package io.github.andrianleah.cathode.core.engine

import android.app.AppOpsManager
import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import io.github.andrianleah.cathode.core.model.WakePermission
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.transform
import kotlin.time.Duration.Companion.seconds

/** Before Android 10 an app came to the front whenever it liked; since then, one that may draw over the others does. */
internal class AndroidOverlay(private val app: Application, private val android: Int = Build.VERSION.SDK_INT) : OverlayDoor {
    /** Twice for each: some versions of Android give the old answer for a moment after they have told of the change. */
    override val changes: Flow<Unit> = callbackFlow {
        val operations = app.getSystemService(AppOpsManager::class.java)
        val listener = AppOpsManager.OnOpChangedListener { _, _ -> trySend(Unit) }
        operations.startWatchingMode(AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW, app.packageName, listener)
        awaitClose { operations.stopWatchingMode(listener) }
    }.conflate().transform {
        emit(Unit)
        delay(SETTLING)
        emit(Unit)
    }

    override fun now(): WakePermission = when {
        android < Build.VERSION_CODES.Q || Settings.canDrawOverlays(app) -> WakePermission.Granted
        screen() != null -> WakePermission.Missing
        else -> WakePermission.Unavailable
    }

    override fun openSettings() {
        screen()?.let { app.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    /** Cathode's own page, or the list of apps on a TV that has only that. */
    private fun screen(): Intent? {
        val list = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
        val own = Intent(list).setData(Uri.fromParts("package", app.packageName, null))
        return listOf(own, list).firstOrNull { it.resolveActivity(app.packageManager) != null }
    }

    private companion object {
        val SETTLING = 1.seconds
    }
}
