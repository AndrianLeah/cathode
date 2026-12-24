package io.github.andrianleah.cathode.casting

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.Locale

/** The application without the engine. */
internal class TestHost : Application(), CastingHost {
    override val waking = MutableStateFlow(true)
    override val spoken = MutableStateFlow(Locale.ENGLISH)

    /** Why Android does not start a service now. */
    var refuses: RuntimeException? = null

    override fun startForegroundService(service: Intent): ComponentName? = refuses?.let { throw it } ?: super.startForegroundService(service)
}
