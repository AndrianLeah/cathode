package io.github.andrianleah.cathode

import android.app.Activity
import android.app.ActivityManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import io.github.andrianleah.cathode.casting.CastingService
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.designsystem.theme.WithLanguage
import io.github.andrianleah.cathode.core.engine.DataSourceGuard
import io.github.andrianleah.cathode.core.engine.EnginePlayback
import io.github.andrianleah.cathode.core.model.Accounts
import io.github.andrianleah.cathode.core.model.Language
import io.github.andrianleah.cathode.core.model.Updates
import io.github.andrianleah.cathode.core.navigation.AccountsCall
import io.github.andrianleah.cathode.core.navigation.ChannelCall
import io.github.andrianleah.cathode.core.navigation.FeatureEntry
import io.github.andrianleah.cathode.core.navigation.SearchKey
import io.github.andrianleah.cathode.di.KeptSettings
import io.github.andrianleah.cathode.shell.Shell
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * The app's screen: every page, and the opening over them. Intent extras of the scripts: [EXTRA_COMPACT] has Cathode in
 * English, and Home compact or not, until it stops, whatever is set, and keeps it from looking for a newer version by
 * itself, whose question would get the script's keys; [EXTRA_VIDEO_ID] plays a video at once, [EXTRA_SMOKE] starts the
 * smoke run, [EXTRA_DATA_SOURCE] stores a player data source without the guard first, as if SmartTube had stored it.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var features: Set<@JvmSuppressWildcards FeatureEntry>
    @Inject lateinit var accounts: Accounts
    @Inject lateinit var searchKey: SearchKey
    @Inject lateinit var channelCall: ChannelCall
    @Inject lateinit var accountsCall: AccountsCall
    @Inject lateinit var updates: Updates
    @Inject lateinit var language: AppLanguage
    @Inject internal lateinit var settings: KeptSettings

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_Cathode)
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null && beginAgain()) return
        if (savedInstanceState == null) handle(intent)
        val showOpening = savedInstanceState == null && !intent.hasExtra(EXTRA_VIDEO_ID) &&
            !intent.getBooleanExtra(EXTRA_SMOKE, false) && intent.channel == null
        if (!intent.hasExtra(EXTRA_COMPACT)) lifecycleScope.launch { updates.lookAsShown(lifecycle) }
        setContent {
            val locale by language.locale.collectAsState()
            CathodeTheme {
                WithLanguage(locale) {
                    Shell(features, accounts, language.locale, searchKey, channelCall, accountsCall)
                    if (showOpening) Opening()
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
        intent.channel?.let(channelCall::call)
    }

    private fun handle(intent: Intent) {
        if (intent.hasExtra(EXTRA_COMPACT)) {
            settings.tryOut(Language.English, compactHome = intent.getBooleanExtra(EXTRA_COMPACT, false))
            language.settle()
        }
        intent.channel?.let(channelCall::call)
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
