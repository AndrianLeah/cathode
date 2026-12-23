package io.github.andrianleah.cathode.feature.channel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.andrianleah.cathode.core.designsystem.component.ActionButton
import io.github.andrianleah.cathode.core.designsystem.component.ChannelPicture
import io.github.andrianleah.cathode.core.designsystem.component.ExactText
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.designsystem.token.Type
import io.github.andrianleah.cathode.core.feed.Above
import io.github.andrianleah.cathode.core.model.Channel
import io.github.andrianleah.cathode.core.model.Playlist

private val NAME = Type.displayMediumEmphasized
private val nameHeight = NAME.lineHeight.value.dp

/** Who [channel] is, over its rows; with a button once it is known whether you have [subscribed], which [onToggle] changes. */
internal fun channelHeader(channel: Channel, subscribed: Boolean?, onToggle: () -> Unit): Above {
    val height = nameHeight + Space.step4 + Size.buttonSmall
    return Above(height + Space.step6, takesFocus = subscribed != null, always = true) { focus ->
        Row(
            Modifier.height(height).padding(start = Space.pageStart, end = Space.playerSide),
            horizontalArrangement = Arrangement.spacedBy(Space.step12),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ChannelPicture(channel, Size.avatarPage, Modifier.testTag("channel's picture"))
            Column(verticalArrangement = Arrangement.spacedBy(Space.step4)) {
                ExactText(channel.title, NAME, SysColor.onSurface, Modifier.testTag("channel's name"))
                Row(
                    Modifier.height(Size.buttonSmall),
                    horizontalArrangement = Arrangement.spacedBy(Space.step6),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (subscribed != null) {
                        val label = if (subscribed) R.string.channel_subscribed else R.string.channel_subscribe
                        ActionButton(stringResource(label), onToggle, focus, chosen = subscribed)
                    }
                    ExactText(channel.subscribers, Type.bodyMedium, SysColor.onSurfaceVariant)
                }
            }
        }
    }
}

/** What [playlist] is called, over its videos, and what the service says of whose it is and how many they are. */
internal fun playlistHeader(playlist: Playlist): Above {
    val height = nameHeight + Space.step4 + Type.bodyMedium.lineHeight.value.dp
    return Above(height + Space.step12, takesFocus = false, always = true) {
        Column(
            Modifier.padding(start = Space.pageStart, end = Space.playerSide),
            verticalArrangement = Arrangement.spacedBy(Space.step4),
        ) {
            ExactText(playlist.title, NAME, SysColor.onSurface)
            ExactText(about(playlist), Type.bodyMedium, SysColor.onSurfaceVariant)
        }
    }
}

@Composable
private fun about(playlist: Playlist): String {
    val said = listOfNotNull(playlist.by, playlist.count).filter(String::isNotBlank)
    return if (said.size == 2) stringResource(R.string.channel_playlist_by, said[0], said[1]) else said.joinToString()
}
