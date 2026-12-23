package io.github.andrianleah.cathode.feature.player

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import io.github.andrianleah.cathode.core.designsystem.component.ActionButton
import io.github.andrianleah.cathode.core.designsystem.component.ChannelPicture
import io.github.andrianleah.cathode.core.designsystem.component.ExactText
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.designsystem.token.Type
import io.github.andrianleah.cathode.core.model.Channel
import io.github.andrianleah.cathode.core.model.Player
import io.github.andrianleah.cathode.core.model.PlayerState

/** The channel the video is from. [onChannel] leaves the video for its page. */
@Composable
internal fun ChannelPane(state: PlayerState, player: Player, entry: FocusRequester, onChannel: (Channel) -> Unit) =
    Column(Modifier.testTag("channel pane")) {
        val channel = state.about?.channel ?: return@Column Spacer(Modifier.fillMaxSize().focusRequester(entry).focusable())
        ChannelPicture(channel, Size.avatarPage, Modifier.testTag("channel's picture"))
        ExactText(
            channel.title, Type.headlineLargeEmphasized, SysColor.onSurface,
            Modifier.padding(top = Space.step8).testTag("channel's name").semantics { heading() }, maxLines = 2,
        )
        if (channel.subscribers.isNotEmpty()) {
            ExactText(
                channel.subscribers, Type.bodyMedium, SysColor.onSurfaceVariant,
                Modifier.padding(top = Space.step1).testTag("channel's subscribers"),
            )
        }
        Row(Modifier.padding(top = Space.step8), Arrangement.spacedBy(Space.step4)) {
            ActionButton(stringResource(R.string.player_go_to_channel), { onChannel(channel) }, Modifier.testTag("go to channel").focusRequester(entry))
            state.yours?.let { SubscribeButton(it.subscribed, player, Modifier.testTag("channel's subscribe")) }
        }
    }

/** Subscribes to the channel, or no longer. */
@Composable
internal fun SubscribeButton(subscribed: Boolean, player: Player, modifier: Modifier) = ActionButton(
    stringResource(if (subscribed) R.string.player_subscribed else R.string.player_subscribe),
    { player.setSubscribed(!subscribed) }, modifier, chosen = subscribed,
)
