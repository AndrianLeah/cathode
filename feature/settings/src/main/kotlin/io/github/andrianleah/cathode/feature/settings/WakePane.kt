package io.github.andrianleah.cathode.feature.settings

import android.app.NotificationManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.andrianleah.cathode.core.designsystem.component.Choice
import io.github.andrianleah.cathode.core.designsystem.component.Fading
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.model.Casting
import io.github.andrianleah.cathode.core.model.WakePermission
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Whether a cast opens Cathode, or what it takes first: the first of these that holds. */
internal enum class Waking {
    Unavailable, Unlinked, Missing, Off, On;

    companion object {
        fun of(permission: WakePermission, linked: Boolean, wakes: Boolean): Waking = when {
            permission == WakePermission.Unavailable -> Unavailable // Nor would a phone help.
            !linked -> Unlinked
            permission == WakePermission.Missing -> Missing
            wakes -> On
            else -> Off
        }
    }
}

/** How long some versions of Android may still give the old answer, in ms. */
private const val SETTLING_MS = 1_000L

/**
 * What Android says of waking up. It is asked as the page comes to the front, since the TV's settings are where it
 * changes, and once more a little later: some versions give the old answer for a moment. [onAnswer] gets each.
 */
@Composable
internal fun rememberPermission(casting: Casting, onAnswer: (WakePermission) -> Unit): State<WakePermission> {
    val permission = remember(casting) { mutableStateOf(casting.permission()) }
    val answered by rememberUpdatedState(onAnswer)
    val scope = rememberCoroutineScope()
    LifecycleResumeEffect(casting) {
        val reading = scope.launch {
            listOf(0L, SETTLING_MS).forEach {
                delay(it)
                permission.value = casting.permission()
                answered(permission.value)
            }
        }
        onPauseOrDispose { reading.cancel() }
    }
    return permission
}

/**
 * What says that a notification shows, where Android shows it: from Android 13 on it shows none of an app that has not
 * asked for them, and Cathode does not, for this one.
 */
@Composable
private fun notificationLine(): Array<String> {
    val manager = LocalContext.current.getSystemService(NotificationManager::class.java)
    var shows by remember(manager) { mutableStateOf(manager.areNotificationsEnabled()) }
    LifecycleResumeEffect(manager) {
        shows = manager.areNotificationsEnabled()
        onPauseOrDispose {}
    }
    return if (shows) arrayOf(stringResource(R.string.settings_wake_notification)) else emptyArray()
}

/** What waking up is, and what it needs. [entry] and [open] are those of its [Answers]. */
@Composable
internal fun WakePane(waking: Waking, entry: FocusRequester, open: () -> Boolean, onSettings: () -> Unit, onNotNow: () -> Unit) {
    val notification = notificationLine()
    Fading(waking.takeIf { it != Waking.Missing }) {
        when (it) {
            Waking.Unavailable -> Lines(stringResource(R.string.settings_wake_unavailable))
            Waking.Unlinked -> Lines(stringResource(R.string.settings_wake_body), stringResource(R.string.settings_wake_link_first))
            Waking.On -> Lines(stringResource(R.string.settings_wake_on_body), *notification)
            else -> Lines(stringResource(R.string.settings_wake_body), *notification)
        }
    }
    Fading(waking == Waking.Missing) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.step8)) {
            Lines(
                stringResource(R.string.settings_wake_ask),
                *notification,
                stringResource(R.string.settings_wake_without),
                title = stringResource(R.string.settings_wake_title),
            )
            Answers(
                entry, open,
                Choice(stringResource(R.string.settings_wake_open), onSettings),
                Choice(stringResource(R.string.settings_wake_not_now), onNotNow),
            )
        }
    }
}
