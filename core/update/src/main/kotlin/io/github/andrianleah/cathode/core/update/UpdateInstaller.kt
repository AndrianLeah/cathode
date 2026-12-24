package io.github.andrianleah.cathode.core.update

import android.app.Activity
import android.app.ActivityManager
import android.app.Application
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * What Android says of an install it has taken, by its [session]. A success is not said: it kills the app, so there is
 * nobody to tell.
 */
sealed interface InstallEvent {
    val session: Int

    /** Android asks. [open] shows its question, and is false when it could not. */
    class Question(override val session: Int, val open: () -> Boolean) : InstallEvent

    data class Cancelled(override val session: Int) : InstallEvent
    data class Failed(override val session: Int) : InstallEvent
}

interface ApkInstaller {
    val events: Flow<InstallEvent>

    /** Whether the app's pages are in front, resumed: its player is not one of them, and no update asks anything over it. */
    val inFront: StateFlow<Boolean>

    fun canInstall(): Boolean

    /**
     * Hands [apk] to Android, in place of anything handed over before; false when Android did not take it. With
     * [profiled] its compile profile goes along where Android takes one. [created] hears of each session before Android
     * can say anything of it, and whether it has the profile. [apk] is left where it is. It blocks.
     */
    fun install(apk: File, profiled: Boolean, created: (session: Int, profiled: Boolean) -> Unit): Boolean

    /** Gives up what was handed over in [session]. */
    fun abandon(session: Int)

    /** The TV's settings where Cathode is allowed to install. */
    fun openSettings()
}

internal const val UPDATE_LOG = "CathodeUpdate"

private const val PROFILE = "assets/dexopt/baseline.prof"
private const val PROFILE_METADATA = "assets/dexopt/baseline.profm"

/** One file of an install session, by the name Android reads it by. */
internal class SessionFile(val name: String, val size: Long, val open: () -> InputStream)

/** The APK, then the dex metadata Android compiles it with as it installs it, which must share its name ("base"). */
internal fun sessionFiles(apk: File, dexMetadata: ByteArray?): List<SessionFile> = listOfNotNull(
    SessionFile("base.apk", apk.length()) { apk.inputStream() },
    dexMetadata?.let { SessionFile("base.dm", it.size.toLong()) { it.inputStream() } },
)

/**
 * The dex metadata of [apk], made of the compile profile the release build puts in it: the same bytes as the `.dm` the
 * build makes for API 28 to 30. Null when it has none.
 */
internal fun dexMetadataOf(apk: File): ByteArray? = try {
    ZipFile(apk).use { zip ->
        val profile = zip.getEntry(PROFILE) ?: return null
        val metadata = zip.getEntry(PROFILE_METADATA) ?: return null
        val made = ByteArrayOutputStream()
        ZipOutputStream(made).use { out ->
            for ((name, entry) in listOf("primary.prof" to profile, "primary.profm" to metadata)) {
                out.putNextEntry(ZipEntry(name))
                zip.getInputStream(entry).use { it.copyTo(out) }
            }
        }
        made.toByteArray()
    }
} catch (e: IOException) {
    Log.w(UPDATE_LOG, "no compile profile: ${e.javaClass.simpleName}")
    null
}

/** A session with [dexMetadata], and one without it when Android refuses that. */
internal fun handOver(dexMetadata: ByteArray?, session: (ByteArray?) -> Boolean): Boolean =
    dexMetadata != null && session(dexMetadata) || session(null)

/**
 * Android's `PackageInstaller`. Android then asks by itself (its question, which [UpdateInstallReceiver] hands on) and
 * refuses an APK that is not signed with the app's key. Make it as the app's screens are made, not later: it watches
 * them from then on, and asks of each whether it [isPages].
 */
class UpdateInstaller(private val context: Context, private val isPages: (Activity) -> Boolean) : ApkInstaller {
    override val events: Flow<InstallEvent> get() = UpdateInstallReceiver.events

    // Before the first screen is seen, the process's own standing says whether there is one.
    private val front = MutableStateFlow(
        ActivityManager.RunningAppProcessInfo().also(ActivityManager::getMyMemoryState).importance ==
            ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND,
    )
    override val inFront: StateFlow<Boolean> = front.asStateFlow()

    init {
        val callbacks = object : Application.ActivityLifecycleCallbacks {
            override fun onActivityResumed(activity: Activity) {
                front.value = isPages(activity)
            }

            override fun onActivityPaused(activity: Activity) {
                front.value = false
            }

            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityStarted(activity: Activity) = Unit
            override fun onActivityStopped(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        }
        (context.applicationContext as Application).registerActivityLifecycleCallbacks(callbacks)
    }

    override fun canInstall(): Boolean = context.packageManager.canRequestPackageInstalls()

    // Android 12 and later read another form of profile, which the APK does not hold: they compile the app when idle.
    override fun install(apk: File, profiled: Boolean, created: (Int, Boolean) -> Unit): Boolean {
        val dexMetadata = if (profiled && Build.VERSION.SDK_INT in 28..30) dexMetadataOf(apk) else null
        return handOver(dexMetadata) { session(apk, it, created) }
    }

    private fun session(apk: File, dexMetadata: ByteArray?, created: (Int, Boolean) -> Unit): Boolean {
        val installer = context.packageManager.packageInstaller
        var sessionId = -1
        return try {
            // Sessions nobody answered keep their copy of an APK.
            installer.mySessions.forEach { abandon(it.sessionId) }
            val files = sessionFiles(apk, dexMetadata)
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            params.setAppPackageName(context.packageName)
            params.setSize(files.sumOf { it.size })
            sessionId = installer.createSession(params)
            installer.openSession(sessionId).use { session ->
                for (file in files) {
                    file.open().use { input ->
                        session.openWrite(file.name, 0, file.size).use { output ->
                            input.copyTo(output)
                            session.fsync(output)
                        }
                    }
                }
                val status = Intent(context, UpdateInstallReceiver::class.java)
                // Mutable: Android adds the status and, when it must ask, its question.
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                val sender = PendingIntent.getBroadcast(context, sessionId, status, flags).intentSender
                created(sessionId, dexMetadata != null)
                session.commit(sender)
            }
            true
        } catch (e: Exception) {
            Log.w(UPDATE_LOG, "install not started: ${e.javaClass.simpleName}")
            if (sessionId >= 0) abandon(sessionId)
            false
        }
    }

    override fun abandon(session: Int) {
        try {
            context.packageManager.packageInstaller.abandonSession(session)
        } catch (e: SecurityException) {
            // Already gone.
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
