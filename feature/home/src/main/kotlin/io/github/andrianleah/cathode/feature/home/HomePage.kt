package io.github.andrianleah.cathode.feature.home

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import io.github.andrianleah.cathode.core.feed.FeedLoader
import io.github.andrianleah.cathode.core.feed.FeedPage
import io.github.andrianleah.cathode.core.feed.rememberRowsState
import io.github.andrianleah.cathode.core.model.Video

/** The app's first page. Back goes to its first card before it leaves the app. */
@Composable
internal fun HomePage(feed: FeedLoader, onOpen: (Video) -> Unit) {
    val state = rememberRowsState()
    val away by remember(state) { derivedStateOf { !state.atStart } }
    BackHandler(enabled = away) { state.toStart() }
    FeedPage(feed, onOpen, state = state)
}
