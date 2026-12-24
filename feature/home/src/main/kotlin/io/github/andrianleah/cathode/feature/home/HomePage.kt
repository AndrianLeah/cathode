package io.github.andrianleah.cathode.feature.home

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.cathode.core.designsystem.component.CardSize
import io.github.andrianleah.cathode.core.feed.FeedPage
import io.github.andrianleah.cathode.core.feed.rememberRowsState
import io.github.andrianleah.cathode.core.model.Video

/** The app's first page, with a line to sign in when it has nothing for you. Back goes to its first card, then out. */
@Composable
internal fun HomePage(model: HomeViewModel, onOpen: (Video) -> Unit, onSignIn: () -> Unit) {
    val state = rememberRowsState()
    val away by remember(state) { derivedStateOf { !state.atStart } }
    BackHandler(enabled = away) { state.toStart() }
    val invitation by model.invitation.collectAsStateWithLifecycle()
    val compact by model.compact.collectAsStateWithLifecycle()
    FeedPage(
        model.feed, onOpen,
        state = state,
        above = remember(invitation, onSignIn) { invitation?.let { signInLine(it, onSignIn) } },
        size = if (compact) CardSize.Compact else CardSize.Default,
    )
}
