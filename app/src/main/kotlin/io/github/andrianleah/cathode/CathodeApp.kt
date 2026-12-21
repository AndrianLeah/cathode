package io.github.andrianleah.cathode

import android.app.Application
import androidx.work.Configuration
import io.github.andrianleah.cathode.core.engine.EngineSetup

class CathodeApp : Application(), Configuration.Provider {
    val smoke = SmokeRun()

    // WorkManager starts when the engine first asks for it, as in SmartTube; its startup initializer is removed from
    // the manifest.
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().build()

    override fun onCreate() {
        super.onCreate()
        EngineSetup.install(this, MainActivity::class.java, PlaybackActivity::class.java)
    }
}
