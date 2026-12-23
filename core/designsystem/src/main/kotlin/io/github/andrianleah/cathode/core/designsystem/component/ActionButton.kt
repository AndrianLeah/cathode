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
import io.github.andrianleah.cathode.core.designsystem.token.Opacity
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.designsystem.token.Type

/** A page's main action; [chosen] once it is done and stays so, as for a channel you have subscribed to. */
@Composable
fun ActionButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, chosen: Boolean = false) =
    Small(label, if (chosen) ButtonLook.Chosen else ButtonLook.Filled, onClick, modifier.testTag("action"))

/** What else there is to do: its label alone. */
@Composable
fun TextButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) =
    Small(label, ButtonLook.Text, onClick, modifier, enabled)

@Composable
private fun Small(label: String, look: ButtonLook, onClick: () -> Unit, modifier: Modifier, enabled: Boolean = true) =
    Button(look, Size.buttonSmall, Space.step8, Corner.small, onClick, modifier, enabled) { focused, color ->
        ExactText(label, if (focused || look != ButtonLook.Text) Type.labelLargeEmphasized else Type.labelLarge, color)
    }

/** The one thing to do over a video: larger, with an icon. */
@Composable
fun PillButton(@DrawableRes icon: Int, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) =
    Button(ButtonLook.Filled, Size.buttonMedium, Space.step12, Corner.medium, onClick, modifier) { _, color ->
        Icon(painterResource(icon), contentDescription = null, Modifier.size(Size.iconButtonMedium), color)
        ExactText(label, Type.titleMediumEmphasized, color)
    }

/** What a button has behind it without the focus, and the colour of its words. */
private enum class ButtonLook(val behind: Color?, val words: Color) {
    Filled(SysColor.primary, SysColor.onPrimary),
    Chosen(SysColor.primaryContainer, SysColor.onPrimaryContainer),
    Text(null, SysColor.onSurface),
}

/** White while it has the focus, its corners tightening while it is pressed; round, unless it is a chosen one. */
@Composable
private fun Button(
    look: ButtonLook,
    height: Dp,
    sides: Dp,
    pressed: Dp,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.(focused: Boolean, color: Color) -> Unit,
) {
    val remote = rememberRemote()
    Row(
        modifier = modifier
            .button(remote, enabled, onClick)
            .height(height)
            .container(remote, look.behind, if (look == ButtonLook.Chosen) Corner.medium else height / 2, pressed)
            .padding(horizontal = sides),
        horizontalArrangement = Arrangement.spacedBy(Space.step4),
        verticalAlignment = Alignment.CenterVertically,
    ) { content(remote.focused, remote.content(if (enabled) look.words else look.words.copy(alpha = Opacity.disabled))) }
}
