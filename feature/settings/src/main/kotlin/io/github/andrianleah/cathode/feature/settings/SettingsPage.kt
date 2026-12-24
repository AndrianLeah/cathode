package io.github.andrianleah.cathode.feature.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.cathode.core.designsystem.component.ListRow
import io.github.andrianleah.cathode.core.designsystem.component.Trailing
import io.github.andrianleah.cathode.core.model.Accounts
import io.github.andrianleah.cathode.core.model.AccountsState
import io.github.andrianleah.cathode.core.model.AppVersion
import io.github.andrianleah.cathode.core.model.Language
import io.github.andrianleah.cathode.core.model.SegmentKind
import io.github.andrianleah.cathode.core.model.Settings
import io.github.andrianleah.cathode.core.model.on

/** The rows of Settings, as they stand. */
private enum class Setting { Accounts, Language, Compact, Skipping, About }

/** What the account in use can set, and what Cathode is. */
@Composable
internal fun SettingsPage(
    settings: Settings, accounts: Accounts, version: AppVersion, onAccounts: () -> Unit, onSkipping: () -> Unit,
) {
    val language by settings.language.collectAsStateWithLifecycle()
    val compact by settings.compactHome.collectAsStateWithLifecycle()
    val skipped by settings.skipped.collectAsStateWithLifecycle()
    val signedIn by accounts.state.collectAsStateWithLifecycle()
    val known = signedIn as? AccountsState.Known
    var on by rememberSaveable { mutableStateOf(Setting.Accounts) }
    val rows = remember { FocusRequester() }
    val languages = remember { FocusRequester() }
    var choosing by remember { mutableStateOf(false) }

    BackHandler(choosing) { rows.requestFocus() }
    Rows(
        stringResource(R.string.settings_name), Setting.entries, on, { on = it }, rows,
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
                    onPress = { languages.requestFocus() }, modifier, chosen = choosing,
                )
                Setting.Compact -> ListRow(
                    stringResource(R.string.settings_row_compact), Trailing.Switch(compact),
                    onPress = { settings.setCompactHome(!compact) }, modifier,
                )
                Setting.Skipping -> ListRow(
                    stringResource(R.string.settings_row_skip), Trailing.Value(howMany(skipped.size)), onSkipping, modifier,
                )
                Setting.About -> ListRow(stringResource(R.string.settings_row_about), Trailing.None, onPress = {}, modifier)
            }
        },
        beside = { setting ->
            when (setting) {
                Setting.Accounts -> when {
                    known == null -> Unit
                    known.current == null -> Lines(stringResource(R.string.settings_sign_in_body))
                    else -> Lines(stringResource(R.string.settings_accounts_body), stringResource(R.string.settings_accounts_own))
                }
                Setting.Language -> Box(Modifier.onFocusChanged { choosing = it.hasFocus }) {
                    LanguagesPane(language, open = { on == Setting.Language }, languages, settings::setLanguage)
                }
                Setting.Compact -> CompactPane(compact)
                Setting.Skipping -> Lines(stringResource(R.string.settings_skip_body))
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
