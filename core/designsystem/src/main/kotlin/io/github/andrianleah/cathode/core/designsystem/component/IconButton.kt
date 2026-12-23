package io.github.andrianleah.cathode.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import io.github.andrianleah.cathode.core.designsystem.token.CathodeColor
import io.github.andrianleah.cathode.core.designsystem.token.Corner
import io.github.andrianleah.cathode.core.designsystem.token.Opacity
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.SysColor

/** How large an [IconButton] is, and its icon in it. */
enum class IconButtonSize(internal val button: Dp, internal val icon: Dp, internal val pressed: Dp) {
    Small(Size.buttonSmall, Size.iconButtonMedium, Corner.small),
    Medium(Size.buttonMedium, Size.iconTransport, Corner.medium),
}

/**
 * A button over a video: its icon alone, in a white circle with the focus. [description] says what OK does. One that
 * is [on] stands on deep red, squarer.
 */
@Composable
fun IconButton(
    @DrawableRes icon: Int,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: IconButtonSize = IconButtonSize.Small,
    enabled: Boolean = true,
    on: Boolean = false,
) {
    val remote = rememberRemote()
    Box(
        modifier = modifier
            .semantics { contentDescription = description }
            .button(remote, enabled, onClick)
            .size(size.button)
            .container(
                remote,
                rest = if (on) SysColor.primaryContainer else null,
                corner = if (on) Corner.medium else size.button / 2,
                pressed = size.pressed,
            ),
        contentAlignment = Alignment.Center,
    ) {
        val rest = when {
            on -> SysColor.onPrimaryContainer
            enabled -> CathodeColor.onVideo
            else -> CathodeColor.onVideo.copy(alpha = Opacity.disabled)
        }
        Icon(painterResource(icon), contentDescription = null, Modifier.size(size.icon), remote.content(rest))
    }
}
