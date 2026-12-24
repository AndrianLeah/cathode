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

/** What Android says of an install: it opens its question when it must ask, and tells the ends that are no success. */
class UpdateInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> ask(context, intent)
            PackageInstaller.STATUS_SUCCESS -> Unit
            PackageInstaller.STATUS_FAILURE_ABORTED -> ended.tryEmit(InstallOutcome.Cancelled)
            else -> failed("status $status")
        }
    }

    private fun ask(context: Context, intent: Intent) {
        val question = if (Build.VERSION.SDK_INT >= 34) {
            intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_INTENT)
        } ?: return failed("no question to ask")
        try {
            context.startActivity(question.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            failed(e.javaClass.simpleName)
        }
    }

    private fun failed(why: String) {
        Log.w(UPDATE_LOG, "install failed: $why")
        ended.tryEmit(InstallOutcome.Failed)
    }

    internal companion object {
        private val ended = MutableSharedFlow<InstallOutcome>(extraBufferCapacity = 4)
        val outcomes: Flow<InstallOutcome> = ended.asSharedFlow()
    }
}
