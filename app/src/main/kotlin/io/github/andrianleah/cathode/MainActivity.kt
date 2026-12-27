package io.github.andrianleah.cathode

import android.app.Activity
import android.app.ActivityManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import dagger.Lazy
import dagger.hilt.android.AndroidEntryPoint
import io.github.andrianleah.cathode.casting.CastingService
import io.github.andrianleah.cathode.core.engine.DataSourceGuard
import io.github.andrianleah.cathode.core.engine.EnginePlayback
import io.github.andrianleah.cathode.core.model.Accounts
import io.github.andrianleah.cathode.core.model.Language
import io.github.andrianleah.cathode.core.model.Reports
import io.github.andrianleah.cathode.core.model.Updates
import io.github.andrianleah.cathode.core.navigation.AccountsCall
import io.github.andrianleah.cathode.core.navigation.ChannelCall
import io.github.andrianleah.cathode.core.navigation.FeatureEntry
import io.github.andrianleah.cathode.core.navigation.SearchKey
import io.github.andrianleah.cathode.di.KeptSettings
import io.github.andrianleah.cathode.feature.report.BeforeAll
import io.github.andrianleah.cathode.shell.Shell
import javax.inject.Inject

/**
 * The app's screen: every page, and the opening over them. Intent extras of the scripts: [EXTRA_COMPACT] has Cathode in
 * English, its cards compact or not, until it stops, whatever is set, and keeps it from looking for a newer version by
 * itself, whose question would get the script's keys, and from beginning with the report of a crash; [EXTRA_VIDEO_ID] plays a video at once, [EXTRA_SMOKE] starts the
 * smoke run, [EXTRA_DATA_SOURCE] stores a player data source without the guard first, as if SmartTube had stored it.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var reports: Reports
    @Inject lateinit var language: AppLanguage
    @Inject internal lateinit var settings: KeptSettings

    // Made once the pages have their turn, after the report of a crash: any of them may be what crashed (MainActivityTest).
    @Inject lateinit var features: Lazy<Set<@JvmSuppressWildcards FeatureEntry>>
    @Inject lateinit var accounts: Lazy<Accounts>
    @Inject lateinit var searchKey: Lazy<SearchKey>
    @Inject lateinit var channelCall: Lazy<ChannelCall>
    @Inject lateinit var accountsCall: Lazy<AccountsCall>
    @Inject lateinit var updates: Lazy<Updates>

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_Cathode)
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null && beginAgain()) return
        if (savedInstanceState == null) handle(intent)
        val showOpening = savedInstanceState == null && intent.opensPages
        val mayReport = intent.mayBeginWithReport(restored = savedInstanceState != null, (application as CathodeApp).takeFirstPages())
        val looksForUpdates = !intent.hasExtra(EXTRA_COMPACT)
        setContent {
            AsSet(language, settings) {
                BeforeAll(reports, mayReport) {
                    Shell(
                        features.get(), accounts.get(), language.locale, searchKey.get(), channelCall.get(), accountsCall.get(),
                        (application as CathodeApp).run::page,
                    )
                    if (showOpening) Opening()
                    if (looksForUpdates) LaunchedEffect(Unit) { updates.get().lookAsShown(lifecycle) }
                }
            }
        }
    }

    /** Android may have refused the service from behind: from here it lets it. */
    override fun onStart() {
        super.onStart()
        CastingService.start(this)
    }

    /** From the player, for the page of a channel: the pages are as they were left under it. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.channel?.let { channelCall.get().call(it) }
    }

    private fun handle(intent: Intent) {
        if (intent.hasExtra(EXTRA_COMPACT)) {
            settings.tryOut(Language.English, compactCards = intent.getBooleanExtra(EXTRA_COMPACT, false))
            language.settle()
        }
        intent.channel?.let { channelCall.get().call(it) }
        if (intent.hasExtra(EXTRA_DATA_SOURCE)) DataSourceGuard.storeRaw(this, intent.getIntExtra(EXTRA_DATA_SOURCE, 0))
        intent.getStringExtra(EXTRA_VIDEO_ID)?.let { EnginePlayback.open(this, it) }
        if (intent.getBooleanExtra(EXTRA_SMOKE, false)) (application as CathodeApp).smoke.start(this)
    }

    companion object {
        const val EXTRA_COMPACT = "compact"
        const val EXTRA_VIDEO_ID = "videoId"
        const val EXTRA_SMOKE = "smoke"
        const val EXTRA_DATA_SOURCE = "dataSource"
    }
}

/** Whether it only opens Cathode, not a video, a channel or a script's run. */
private val Intent.opensPages
    get() = !hasExtra(MainActivity.EXTRA_VIDEO_ID) && !getBooleanExtra(MainActivity.EXTRA_SMOKE, false) && channel == null

/**
 * Whether the report of a crash may come before the pages. They may be [restored] ones: under a player that crashed
 * Android brings them back by itself, as the [first] of a new process. Restored in the same one they only change.
 */
internal fun Intent.mayBeginWithReport(restored: Boolean, first: Boolean): Boolean =
    opensPages && !hasExtra(MainActivity.EXTRA_COMPACT) && (!restored || first)

/**
 * Whether these pages, opened over others of Cathode's, are closing for that. A cast may have opened the player with no
 * pages under it: Back from these would lead to that video, so they begin the task again, and the player goes: it has
 * written down its place. Over the pages themselves, which Android does when Cathode is opened in another way than the
 * first time, these only go: what you had left is there again, a video too.
 */
internal fun Activity.beginAgain(): Boolean {
    if (intent.channel != null) return false
    // Not from isTaskRoot: over a player, which gives its task up to them, most versions of Android say it of these too.
    val overPlayer = isOverPlayer()
    if (isTaskRoot && !overPlayer) return false
    if (overPlayer) startActivity(Intent(intent).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
    finish()
    return true
}

@Suppress("DEPRECATION") // The task's id has another name since Android 10, which 8 and 9 do not know.
private fun Activity.isOverPlayer(): Boolean = getSystemService(ActivityManager::class.java).appTasks.any {
    val task = it.taskInfo
    task?.id == taskId && task.baseActivity?.className == PlaybackActivity::class.java.name
}
