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
import io.github.andrianleah.cathode.core.designsystem.token.CathodeColor
import io.github.andrianleah.cathode.core.designsystem.token.Corner
import io.github.andrianleah.cathode.core.designsystem.token.Opacity
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.SysColor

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
    enabled: Boolean = true,
    on: Boolean = false,
) {
    val remote = rememberRemote()
    Box(
        modifier = modifier
            .semantics { contentDescription = description }
            .button(remote, enabled, onClick)
            .size(Size.buttonSmall)
            .container(
                remote,
                rest = if (on) SysColor.primaryContainer else null,
                corner = if (on) Corner.medium else Size.buttonSmall / 2,
                pressed = Corner.small,
            ),
        contentAlignment = Alignment.Center,
    ) {
        val rest = when {
            on -> SysColor.onPrimaryContainer
            enabled -> CathodeColor.onVideo
            else -> CathodeColor.onVideo.copy(alpha = Opacity.disabled)
        }
        Icon(painterResource(icon), contentDescription = null, Modifier.size(Size.iconButtonMedium), remote.content(rest))
    }
}
