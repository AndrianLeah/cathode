package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import io.github.andrianleah.cathode.core.designsystem.token.Corner
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.designsystem.token.Type
import io.github.andrianleah.cathode.core.model.Channel

/** A [channel] to press where it is one thing among others: its picture and its name, on white with the focus. */
@Composable
fun ChannelButton(channel: Channel, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val remote = rememberRemote()
    Row(
        modifier = modifier
            .button(remote, onClick = onClick)
            .height(Size.buttonMedium)
            .container(remote, rest = null, corner = Size.buttonMedium / 2, pressed = Corner.large)
            .padding(start = Space.step4, end = Space.step12),
        horizontalArrangement = Arrangement.spacedBy(Space.step5),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(channel.title, channel.pictureUrl, Size.avatarRow)
        Column {
            ExactText(channel.title, Type.titleMediumEmphasized, remote.content(SysColor.onSurface))
            if (channel.subscribers.isNotEmpty()) ExactText(channel.subscribers, Type.bodySmall, remote.content(SysColor.onSurfaceVariant))
        }
    }
}
