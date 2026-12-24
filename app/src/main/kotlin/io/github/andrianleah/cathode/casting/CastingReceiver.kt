package io.github.andrianleah.cathode.casting

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Has the TV hear a cast again once it has started, or Cathode has been updated, without anybody opening it. */
class CastingReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) CastingService.start(context)
    }
}
