package io.github.andrianleah.cathode

import android.app.Application
import androidx.work.Configuration
import dagger.Lazy
import dagger.hilt.android.HiltAndroidApp
import io.github.andrianleah.cathode.core.engine.EngineSetup
import io.github.andrianleah.cathode.core.model.Accounts
import io.github.andrianleah.cathode.core.model.Feeds
import io.github.andrianleah.cathode.core.model.Lists
import javax.inject.Inject

@HiltAndroidApp
class CathodeApp : Application(), Configuration.Provider {
    // Made only when asked for: they need the engine, which onCreate installs after Hilt has given these.
    @Inject internal lateinit var accounts: Lazy<Accounts>
    @Inject internal lateinit var feeds: Lazy<Feeds>
    @Inject internal lateinit var lists: Lazy<Lists>
    val smoke by lazy { SmokeRun(feeds.get(), accounts.get(), lists.get()) }

    // WorkManager starts when the engine first asks for it, as in SmartTube; its startup initializer is removed from
    // the manifest.
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().build()

    override fun onCreate() {
        super.onCreate()
        EngineSetup.install(this, MainActivity::class.java, PlaybackActivity::class.java)
        // Before any activity shows: they must see it come.
        accounts.get()
    }
}
