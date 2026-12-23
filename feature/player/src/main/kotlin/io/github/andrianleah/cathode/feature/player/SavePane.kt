package io.github.andrianleah.cathode.feature.player

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.andrianleah.cathode.core.designsystem.component.OptionColumn
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.model.Player
import io.github.andrianleah.cathode.core.model.PlaylistChoice
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/** Your playlists, to put the video in or to take it out of. */
@Composable
internal fun SavePane(player: Player, entry: FocusRequester) =
    Pane(stringResource(R.string.player_save_to), Modifier.testTag("save pane"), Space.step10) {
        var asked by remember { mutableIntStateOf(0) }
        val answer by produceState<Result<List<PlaylistChoice>>?>(null, player, asked) {
            value = null
            player.playlists().map { Result.success(it) }.catch { emit(Result.failure(it)) }.collect { value = it }
        }
        val playlists = answer?.getOrNull()
        when {
            answer == null -> PaneLoading(entry)
            playlists == null -> Says(stringResource(R.string.player_save_failed), stringResource(R.string.player_try_again), { asked++ }, entry)
            playlists.isEmpty() -> Says(stringResource(R.string.player_save_none), entry = entry)
            else -> OptionColumn(
                playlists.map { it.title }, playlists.indices.filter { playlists[it].has }.toSet(),
                { index -> playlists[index].let { player.setSaved(it, !it.has) } }, Modifier.fillMaxSize().focusRequester(entry),
            )
        }
    }
