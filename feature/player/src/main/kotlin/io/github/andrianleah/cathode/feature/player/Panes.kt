package io.github.andrianleah.cathode.feature.player

import androidx.annotation.StringRes
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.andrianleah.cathode.core.designsystem.component.OptionColumn
import io.github.andrianleah.cathode.core.designsystem.component.OptionRow
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.model.Channel
import io.github.andrianleah.cathode.core.model.Player
import io.github.andrianleah.cathode.core.model.PlayerState
import io.github.andrianleah.cathode.core.model.Quality
import io.github.andrianleah.cathode.core.model.Track
import kotlinx.coroutines.flow.emptyFlow
import java.text.NumberFormat

private const val NORMAL = 1f
private val SPEEDS = listOf(0.75f, NORMAL, 1.25f, 1.5f, 2f)

/** What stands beside the video; [entry] gives it the focus. */
@Composable
internal fun Beside(
    pane: Showing, state: PlayerState, comments: CommentsState?, player: Player, screen: PlayerScreenState, entry: FocusRequester,
    onChannel: (Channel) -> Unit,
) {
    when (pane) {
        Showing.Settings -> SettingsPane(state, player, entry)
        Showing.Captions -> CaptionsPane(state, player, entry)
        Showing.Comments ->
            if (comments == null) TitleAlone(R.string.player_comments, "comments pane", entry) else CommentsPane(comments, entry)
        Showing.Chat -> ChatPane(state.about?.chat ?: emptyFlow(), entry)
        Showing.Description -> DescriptionPane(state, entry) { screen.open(Showing.Channel) }
        Showing.Save -> SavePane(player, entry)
        Showing.Channel -> ChannelPane(state, player, entry, onChannel)
        else -> Unit
    }
}

@Composable
private fun TitleAlone(@StringRes title: Int, tag: String, entry: FocusRequester) =
    Pane(stringResource(title), Modifier.testTag(tag)) { Spacer(Modifier.fillMaxSize().focusRequester(entry).focusable()) }

/** What [entry] gives the focus to: the setting it was last on, or the nearest one that is left. */
@Composable
internal fun SettingsPane(state: PlayerState, player: Player, entry: FocusRequester) {
    val settings = listOf(quality(state.quality, player), speed(state.speed, player), audio(state, player))
        .filter { it.options.size > 1 }
    var last by remember { mutableIntStateOf(0) }
    val places = remember { List(3) { FocusRequester() } }
    Pane(stringResource(R.string.player_settings), Modifier.testTag("settings pane"), Space.step10) {
        Column(
            Modifier
                .focusRequester(entry)
                .focusProperties { onEnter = { places[last.coerceAtMost(settings.lastIndex)].requestFocus() } }
                .focusGroup(),
            Arrangement.spacedBy(Space.step14),
        ) {
            settings.forEachIndexed { index, setting ->
                key(setting.name) {
                    OptionRow(
                        setting.name, setting.options, setting.chosen, setting.onChoose,
                        Modifier.focusRequester(places[index]).onFocusChanged { if (it.hasFocus) last = index },
                    )
                }
            }
        }
    }
}

@Composable
internal fun CaptionsPane(state: PlayerState, player: Player, entry: FocusRequester) =
    Pane(stringResource(R.string.player_captions), Modifier.testTag("captions pane"), Space.step10) {
        val all = state.captions.all
        // Another video's start again from its chosen one.
        key(all) {
            OptionColumn(
                listOf(stringResource(R.string.player_captions_off)) + all.map { it.label() },
                chosen = all.indexOf(state.captions.chosen) + 1,
                onChoose = { player.setCaptions(all.getOrNull(it - 1)) },
                Modifier.fillMaxSize().focusRequester(entry),
            )
        }
    }

private class Setting(val name: String, val options: List<String>, val chosen: Int, val onChoose: (Int) -> Unit)

@Composable
private fun quality(quality: Quality, player: Player): Setting {
    val auto = quality.auto?.let { stringResource(R.string.player_quality_auto_height, it) }
    return Setting(
        stringResource(R.string.player_quality),
        listOf(auto ?: stringResource(R.string.player_quality_auto)) +
            quality.heights.map { stringResource(R.string.player_quality_height, it) },
        chosen = quality.heights.indexOf(quality.chosen) + 1,
        onChoose = { player.setQuality(quality.heights.getOrNull(it - 1)) },
    )
}

@Composable
private fun speed(speed: Float, player: Player): Setting {
    // The engine keeps one for each channel, which may be none of these.
    val speeds = (SPEEDS + speed).distinct().sorted()
    val numbers = NumberFormat.getInstance(LocalConfiguration.current.locales[0])
    return Setting(
        stringResource(R.string.player_speed),
        speeds.map {
            if (it == NORMAL) stringResource(R.string.player_speed_normal)
            else stringResource(R.string.player_speed_times, numbers.format(it))
        },
        chosen = speeds.indexOf(speed),
        onChoose = { player.setSpeed(speeds[it]) },
    )
}

@Composable
private fun audio(state: PlayerState, player: Player) = Setting(
    stringResource(R.string.player_audio),
    state.audio.all.map { it.label() },
    chosen = state.audio.all.indexOf(state.audio.chosen),
    onChoose = { player.setAudio(state.audio.all[it]) },
)

@Composable
private fun Track.label(): String = if (automatic) stringResource(R.string.player_track_automatic, name) else name
