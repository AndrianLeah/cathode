package io.github.andrianleah.cathode

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import androidx.work.Configuration as WorkConfiguration
import dagger.Lazy
import dagger.hilt.android.HiltAndroidApp
import io.github.andrianleah.cathode.casting.CastingHost
import io.github.andrianleah.cathode.casting.CastingService
import io.github.andrianleah.cathode.core.engine.EngineCasting
import io.github.andrianleah.cathode.core.engine.EngineSetup
import io.github.andrianleah.cathode.core.model.Accounts
import io.github.andrianleah.cathode.core.model.Channels
import io.github.andrianleah.cathode.core.model.Connection
import io.github.andrianleah.cathode.core.model.Feeds
import io.github.andrianleah.cathode.core.model.Lists
import io.github.andrianleah.cathode.core.model.Reports
import io.github.andrianleah.cathode.core.model.Search
import io.github.andrianleah.cathode.core.model.Settings
import io.github.andrianleah.cathode.core.report.RunWatch
import io.github.andrianleah.cathode.core.report.watchRun
import io.github.andrianleah.cathode.di.installedVersionName
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class CathodeApp : Application(), WorkConfiguration.Provider, CastingHost {
    @Inject lateinit var language: AppLanguage
    @Inject lateinit var settings: Settings
    @Inject internal lateinit var connection: Connection

    // Made only when asked for: they need the engine, which onCreate installs after Hilt has given these.
    @Inject internal lateinit var accounts: Lazy<Accounts>
    @Inject internal lateinit var feeds: Lazy<Feeds>
    @Inject internal lateinit var lists: Lazy<Lists>
    @Inject internal lateinit var search: Lazy<Search>
    @Inject internal lateinit var channels: Lazy<Channels>
    @Inject internal lateinit var casting: Lazy<EngineCasting>
    @Inject internal lateinit var reports: Lazy<Reports>
    val smoke by lazy { SmokeRun(feeds.get(), accounts.get(), lists.get(), search.get(), channels.get()) }

    /** How this run goes, for the next to tell. */
    internal lateinit var run: RunWatch
        private set

    private var hadPages = false

    /** Whether the pages that ask are the first since Cathode began to run. */
    internal fun takeFirstPages(): Boolean = !hadPages.also { hadPages = true }

    override val waking get() = casting.get().waking
    override val spoken get() = language.locale

    // WorkManager starts when the engine first asks for it, as in SmartTube; its startup initializer is removed from
    // the manifest.
    override val workManagerConfiguration: WorkConfiguration
        get() = WorkConfiguration.Builder().build()

    /** Before all else, so that an error in what starts Cathode is written down too. */
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        run = watchRun(this, installedVersionName(base))
    }

    override fun onCreate() {
        super.onCreate()
        if (run.lastMayHaveCrashed) reports.get() // It looks by itself, also at a start that shows no report.
        EngineSetup.install(this, MainActivity::class.java, PlaybackActivity::class.java, language.tag)
        // Before any activity shows, both: they must see it come. What is launched here runs only after the first has.
        accounts.get()
        val waking = waking
        MainScope().launch { waking.collect { if (it) CastingService.start(this@CathodeApp) } }
    }

    /** Before the activities hear of it, and those that Android makes again for it are made. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        language.deviceIs(Resources.getSystem().configuration.locales[0])
    }
}
