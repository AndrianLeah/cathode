package io.github.andrianleah.cathode.core.update

import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.util.Log
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * What Android says of an install, handed to whoever keeps the updates. It opens nothing by itself: an answer that
 * nobody waits for any more, or one with no screen of Cathode to stand over, is not asked.
 */
class UpdateInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val session = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1)
        when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> ask(context.applicationContext, intent, session)
            PackageInstaller.STATUS_SUCCESS -> Unit
            PackageInstaller.STATUS_FAILURE_ABORTED -> said.tryEmit(InstallEvent.Cancelled(session))
            else -> failed(session, "status $status")
        }
    }

    private fun ask(context: Context, intent: Intent, session: Int) {
        val question = if (Build.VERSION.SDK_INT >= 34) {
            intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_INTENT)
        } ?: return failed(session, "no question to ask")
        said.tryEmit(
            InstallEvent.Question(session) {
                try {
                    context.startActivity(question.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    true
                } catch (e: ActivityNotFoundException) {
                    Log.w(UPDATE_LOG, "install failed: ${e.javaClass.simpleName}")
                    false
                }
            },
        )
    }

    private fun failed(session: Int, why: String) {
        Log.w(UPDATE_LOG, "install failed: $why")
        said.tryEmit(InstallEvent.Failed(session))
    }

    internal companion object {
        private val said = MutableSharedFlow<InstallEvent>(extraBufferCapacity = 4)
        val events: Flow<InstallEvent> = said.asSharedFlow()
    }
}
