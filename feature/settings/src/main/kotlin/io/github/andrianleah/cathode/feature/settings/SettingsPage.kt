package io.github.andrianleah.cathode.feature.settings

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.cathode.core.designsystem.component.ListRow
import io.github.andrianleah.cathode.core.designsystem.component.Trailing
import io.github.andrianleah.cathode.core.designsystem.component.isDown
import io.github.andrianleah.cathode.core.designsystem.component.isRepeated
import io.github.andrianleah.cathode.core.model.Accounts
import io.github.andrianleah.cathode.core.model.AccountsState
import io.github.andrianleah.cathode.core.model.AppVersion
import io.github.andrianleah.cathode.core.model.Casting
import io.github.andrianleah.cathode.core.model.Language
import io.github.andrianleah.cathode.core.model.Reports
import io.github.andrianleah.cathode.core.model.SegmentKind
import io.github.andrianleah.cathode.core.model.Settings
import io.github.andrianleah.cathode.core.model.Updates
import io.github.andrianleah.cathode.core.model.WakePermission
import io.github.andrianleah.cathode.core.model.on
import io.github.andrianleah.cathode.core.navigation.LocalQuiet
import kotlinx.coroutines.launch

/** The rows of Settings, as they stand. */
private enum class Setting { Accounts, Language, Compact, Skipping, Link, Wake, Updates, Report, About }

/** What the account in use can set, the phones that cast to this TV, and what Cathode is. */
@Composable
internal fun SettingsPage(
    settings: Settings, accounts: Accounts, casting: Casting, updates: Updates, reports: Reports, version: AppVersion,
    onAccounts: () -> Unit, onSkipping: () -> Unit, onReport: () -> Unit,
) {
    val language by settings.language.collectAsStateWithLifecycle()
    val compact by settings.compactCards.collectAsStateWithLifecycle()
    val skipped by settings.skipped.collectAsStateWithLifecycle()
    val signedIn by accounts.state.collectAsStateWithLifecycle()
    val known = signedIn as? AccountsState.Known
    var on by rememberSaveable { mutableStateOf(Setting.Accounts) }
    val rows = remember { FocusRequester() }
    val languages = remember { FocusRequester() }
    // Whether the focus is on this page, and whether it is in what stands beside the rows.
    var here by remember { mutableStateOf(false) }
    var inside by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    val quiet = LocalQuiet.current
    val linked by casting.linked.collectAsStateWithLifecycle()
    val link = remember(casting) { PhoneLink(casting, scope) }
    val linkRow = remember { FocusRequester() }

    val wakes by casting.wakes.collectAsStateWithLifecycle()
    val wakeAnswers = remember { FocusRequester() }
    var allowing by rememberSaveable { mutableStateOf(false) } // The TV's settings are open to allow it.
    val permission by rememberPermission(casting) {
        if (allowing && it == WakePermission.Granted) {
            allowing = false
            casting.setWakes(true)
        }
    }
    val waking = Waking.of(permission, linked, wakes)
    LaunchedEffect(waking) { if (inside && on == Setting.Wake && waking != Waking.Missing) rows.requestFocus() }

    BackHandler(inside || link.asking) {
        link.end()
        if (inside) rows.requestFocus() // From one of the rows this would lead to the first.
    }
    Rows(
        stringResource(R.string.settings_name), Setting.entries, on,
        onOn = {
            on = it
            if (it != Setting.Link || !link.asking) link.end()
        },
        rows,
        row = { setting, modifier ->
            when (setting) {
                Setting.Accounts -> ListRow(
                    stringResource(R.string.settings_row_accounts),
                    Trailing.Value(known?.let { it.current?.name ?: stringResource(R.string.settings_sign_in) }.orEmpty()),
                    onAccounts, modifier,
                )
                Setting.Language -> ListRow(
                    stringResource(R.string.settings_row_language),
                    Trailing.Value(checkNotNull(Language.Device.on(LocalConfiguration.current.locales[0]).ownName)),
                    onPress = { languages.requestFocus() }, modifier, chosen = inside && on == Setting.Language,
                )
                Setting.Compact -> ListRow(
                    stringResource(R.string.settings_row_compact), Trailing.Switch(compact),
                    onPress = { settings.setCompactCards(!compact) }, modifier,
                )
                Setting.Skipping -> ListRow(
                    stringResource(R.string.settings_row_skip), Trailing.Value(howMany(skipped.size)), onSkipping, modifier,
                )
                Setting.Link -> ListRow(
                    stringResource(R.string.settings_row_link),
                    Trailing.Value(if (linked) stringResource(R.string.settings_linked) else ""),
                    onPress = link::ask,
                    modifier.focusRequester(linkRow).onKeyEvent { event ->
                        event.isDown(Key.DirectionRight).also { if (it && !event.isRepeated) link.ask() }
                    },
                    chosen = inside && on == Setting.Link,
                )
                Setting.Wake -> ListRow(
                    stringResource(R.string.settings_row_wake), Trailing.Switch(waking == Waking.On),
                    onPress = {
                        when (waking) {
                            Waking.Unavailable -> Unit
                            Waking.Unlinked -> linkRow.requestFocus()
                            Waking.Missing -> wakeAnswers.requestFocus()
                            Waking.Off, Waking.On -> casting.setWakes(waking == Waking.Off)
                        }
                    },
                    modifier, chosen = inside && on == Setting.Wake,
                )
                Setting.Updates -> ListRow(
                    stringResource(R.string.settings_row_updates),
                    Trailing.Value(stringResource(R.string.settings_updates_version, version.name)),
                    onPress = {
                        quiet.expected() // The question of the version it finds.
                        scope.launch { updates.look(asked = true) }
                    },
                    modifier,
                )
                Setting.Report -> ListRow(stringResource(R.string.settings_row_report), Trailing.Value(""), onReport, modifier)
                Setting.About -> ListRow(stringResource(R.string.settings_row_about), Trailing.None, onPress = {}, modifier)
            }
        },
        modifier = Modifier.onFocusChanged {
            here = it.hasFocus
            if (!here && link.asking) link.end() // But a code that is there stays, under a question over the page.
        },
        onInside = {
            if (inside && !it) allowing = false
            inside = it
        },
        beside = { setting ->
            when (setting) {
                Setting.Accounts -> when {
                    known == null -> Unit
                    known.current == null -> Lines(stringResource(R.string.settings_sign_in_body))
                    else -> Lines(stringResource(R.string.settings_accounts_body), stringResource(R.string.settings_accounts_own))
                }
                Setting.Language -> LanguagesPane(language, open = { on == Setting.Language }, languages, settings::setLanguage)
                Setting.Compact -> CompactPane(compact)
                Setting.Skipping -> Lines(stringResource(R.string.settings_skip_body))
                Setting.Link -> LinkPane(
                    link, linked, here = { here },
                    onDone = {
                        casting.setLinked()
                        rows.requestFocus()
                    },
                    onRow = { rows.requestFocus() },
                )
                Setting.Wake -> WakePane(
                    waking, wakeAnswers, open = { on == Setting.Wake && waking == Waking.Missing },
                    onSettings = {
                        allowing = true
                        casting.openSettings()
                    },
                    onNotNow = { rows.requestFocus() },
                )
                Setting.Updates -> UpdatesPane(updates, open = { on == Setting.Updates })
                Setting.Report -> ReportPane(reports)
                Setting.About -> AboutPane(version.name)
            }
        },
    )
}

/** How many of the kinds of part are skipped. */
@Composable
private fun howMany(on: Int): String = when (on) {
    0 -> stringResource(R.string.settings_skip_off)
    SegmentKind.entries.size -> stringResource(R.string.settings_skip_all)
    else -> stringResource(R.string.settings_skip_some, on, SegmentKind.entries.size)
}
