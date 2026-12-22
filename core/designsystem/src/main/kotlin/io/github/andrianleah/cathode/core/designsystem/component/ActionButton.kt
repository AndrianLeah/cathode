package io.github.andrianleah.cathode.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import io.github.andrianleah.cathode.core.designsystem.token.Corner
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.designsystem.token.Type

/** A page's main action. */
@Composable
fun ActionButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) =
    Filled(Size.buttonSmall, Space.step8, Corner.small, onClick, modifier.testTag("action")) { focused, color ->
        ExactText(label, if (focused) Type.labelLargeEmphasized else Type.labelLarge, color)
    }

/** The one thing to do over a video: larger, with an icon. */
@Composable
fun PillButton(@DrawableRes icon: Int, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) =
    Filled(Size.buttonMedium, Space.step12, Corner.medium, onClick, modifier) { focused, color ->
        Icon(painterResource(icon), contentDescription = null, Modifier.size(Size.iconButtonMedium), color)
        ExactText(label, if (focused) Type.titleMediumEmphasized else Type.titleMedium, color)
    }

/** Red, white while it has the focus, its corners tightening while it is pressed. */
@Composable
private fun Filled(
    height: Dp,
    sides: Dp,
    pressed: Dp,
    onClick: () -> Unit,
    modifier: Modifier,
    content: @Composable RowScope.(focused: Boolean, color: Color) -> Unit,
) {
    val remote = rememberRemote()
    Row(
        modifier = modifier
            .button(remote, onClick = onClick)
            .height(height)
            .container(remote, SysColor.primary, corner = height / 2, pressed)
            .padding(horizontal = sides),
        horizontalArrangement = Arrangement.spacedBy(Space.step4),
        verticalAlignment = Alignment.CenterVertically,
    ) { content(remote.focused, remote.content(SysColor.onPrimary)) }
}
