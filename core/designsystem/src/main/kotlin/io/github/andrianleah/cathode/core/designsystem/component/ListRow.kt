package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import io.github.andrianleah.cathode.core.designsystem.R
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.designsystem.token.Type

/** What stands at the end of a [ListRow]. */
@Immutable
sealed interface Trailing {
    data object None : Trailing

    /** What it is set to, and an arrow, since the row opens something; without a [text] the arrow alone. */
    data class Value(val text: String) : Trailing

    /** The row turns something on and off. */
    data class Switch(val on: Boolean) : Trailing
}

/** The most that a value takes of its row, so that its name is always there to read. */
private val VALUE = Size.list / 2

/** A setting: its name, and at its end what it is set to. [chosen]: the focus is in what the row shows beside it. */
@Composable
fun ListRow(
    label: String,
    trailing: Trailing,
    onPress: () -> Unit,
    modifier: Modifier = Modifier,
    chosen: Boolean = false,
) {
    val remote = rememberRemote()
    val pressed = when (trailing) {
        is Trailing.Switch -> modifier.check(remote, trailing.on, onPress, Role.Switch)
        else -> modifier.button(remote, onClick = onPress)
    }
    val value = (trailing as? Trailing.Value)?.text.orEmpty()
    Row(
        pressed
            .saysAll(if (value.isEmpty()) label else "$label, $value")
            .size(Size.list, Size.listRow)
            .listRow(remote, chosen)
            .padding(horizontal = Space.step8),
        Arrangement.spacedBy(Space.step4),
        Alignment.CenterVertically,
    ) {
        ExactText(
            label,
            if (chosen || remote.focused) Type.titleMediumEmphasized else Type.titleMedium,
            remote.content(if (chosen) SysColor.onPrimaryContainer else SysColor.onSurface),
            Modifier.weight(1f),
        )
        when (trailing) {
            Trailing.None -> Unit
            is Trailing.Value -> {
                val ink = remote.content(if (chosen) SysColor.onPrimaryContainer else SysColor.onSurfaceVariant)
                if (value.isNotEmpty()) ExactText(value, Type.titleMedium, ink, Modifier.widthIn(max = VALUE))
                Icon(painterResource(R.drawable.symbol_chevron_right), contentDescription = null, Modifier.size(Size.iconRow), ink)
            }
            is Trailing.Switch -> Switch(trailing.on)
        }
    }
}
