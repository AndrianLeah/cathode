package io.github.andrianleah.cathode.core.update

import android.app.Activity
import android.app.Application
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import java.io.File
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** How an install that Android had taken ended without one. A success kills the app: there is nobody to tell. */
enum class InstallOutcome { Cancelled, Failed }

interface ApkInstaller {
    val outcomes: Flow<InstallOutcome>

    /** Each time one of the app's screens comes back to the front. */
    val returns: Flow<Unit>

    fun canInstall(): Boolean

    /** Hands [apk] to Android and deletes it; false when Android did not take it. It blocks. */
    fun install(apk: File): Boolean

    /** The TV's settings where Cathode is allowed to install. */
    fun openSettings()
}

internal const val UPDATE_LOG = "CathodeUpdate"

/**
 * Android's `PackageInstaller`. Android then asks by itself (its question, opened by [UpdateInstallReceiver]) and
 * refuses an APK that is not signed with the app's key.
 */
class UpdateInstaller(private val context: Context) : ApkInstaller {
    override val outcomes: Flow<InstallOutcome> get() = UpdateInstallReceiver.outcomes

    override val returns: Flow<Unit> = callbackFlow {
        val app = context.applicationContext as Application
        val callbacks = object : Application.ActivityLifecycleCallbacks {
            override fun onActivityResumed(activity: Activity) {
                trySend(Unit)
            }

            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityStarted(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivityStopped(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        }
        app.registerActivityLifecycleCallbacks(callbacks)
        awaitClose { app.unregisterActivityLifecycleCallbacks(callbacks) }
    }

    override fun canInstall(): Boolean = context.packageManager.canRequestPackageInstalls()

    override fun install(apk: File): Boolean {
        val installer = context.packageManager.packageInstaller
        var sessionId = -1
        return try {
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            params.setAppPackageName(context.packageName)
            params.setSize(apk.length())
            sessionId = installer.createSession(params)
            installer.openSession(sessionId).use { session ->
                apk.inputStream().use { input ->
                    session.openWrite("base.apk", 0, apk.length()).use { output ->
                        input.copyTo(output)
                        session.fsync(output)
                    }
                }
                val status = Intent(context, UpdateInstallReceiver::class.java)
                // Mutable: Android adds the status and, when it must ask, its question.
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                session.commit(PendingIntent.getBroadcast(context, sessionId, status, flags).intentSender)
            }
            true
        } catch (e: Exception) {
            Log.w(UPDATE_LOG, "install not started: ${e.javaClass.simpleName}")
            if (sessionId >= 0) abandon(installer, sessionId)
            false
        } finally {
            apk.delete()
        }
    }

    private fun abandon(installer: PackageInstaller, sessionId: Int) {
        try {
            installer.abandonSession(sessionId)
        } catch (e: SecurityException) {
            Log.w(UPDATE_LOG, "session not given up: ${e.javaClass.simpleName}")
        }
    }

    override fun openSettings() {
        val settings = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
        try {
            context.startActivity(settings.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            Log.w(UPDATE_LOG, "no settings screen for installing: ${e.javaClass.simpleName}")
        }
    }
}
