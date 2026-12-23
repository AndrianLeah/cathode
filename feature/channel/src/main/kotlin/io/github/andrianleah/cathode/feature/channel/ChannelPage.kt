package io.github.andrianleah.cathode.feature.channel

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.cathode.core.designsystem.R as Icons
import io.github.andrianleah.cathode.core.feed.EmptyText
import io.github.andrianleah.cathode.core.feed.FeedPage
import io.github.andrianleah.cathode.core.model.Card

/** A channel: who it is, a button to subscribe to it, and the service's rows of its videos, playlists and other channels. */
@Composable
internal fun ChannelPage(model: ChannelViewModel, onOpen: (Card) -> Unit) {
    val subscribed by model.subscribed.collectAsStateWithLifecycle()
    FeedPage(
        model.feed,
        onOpen,
        above = remember(model, subscribed) { channelHeader(model.channel, subscribed, model::toggle) },
        empty = EmptyText(
            stringResource(R.string.channel_empty), stringResource(R.string.channel_empty_body), Icons.drawable.symbol_subscriptions,
        ),
    )
}
