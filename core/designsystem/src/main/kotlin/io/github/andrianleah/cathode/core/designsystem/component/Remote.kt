package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import io.github.andrianleah.cathode.core.designsystem.token.Corner
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Springs
import io.github.andrianleah.cathode.core.designsystem.token.SysColor

/** What a button knows of the remote: whether it has the focus, and whether OK is down on it. */
@Stable
internal class Remote(val source: MutableInteractionSource, pressed: State<Boolean>) {
    // Not from the source: that one tells nothing to who starts listening after the focus has landed.
    var focused by mutableStateOf(false)
        private set
    val pressed by pressed

    fun Modifier.watched() = onFocusChanged { focused = it.isFocused }
}

@Composable
internal fun rememberRemote(): Remote {
    val source = remember { MutableInteractionSource() }
    val pressed = source.collectIsPressedAsState()
    return remember { Remote(source, pressed) }
}

/** A button of [remote]'s; the focus passes over it when it is not [enabled]. */
internal fun Modifier.button(remote: Remote, enabled: Boolean = true, onClick: () -> Unit) = with(remote) {
    watched().clickable(source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
}

/** One of several to choose from. */
internal fun Modifier.choice(
    remote: Remote, chosen: Boolean, onChoose: () -> Unit, role: Role = Role.RadioButton,
) = with(remote) {
    watched().selectable(chosen, source, indication = null, role = role, onClick = onChoose)
}

/** One of several that can all be on. */
internal fun Modifier.check(
    remote: Remote, checked: Boolean, onToggle: () -> Unit, role: Role = Role.Checkbox,
) = with(remote) {
    watched().toggleable(checked, source, indication = null, role = role) { onToggle() }
}

/**
 * Says [words] for all that is inside. With a service on that reads the screen, or only the remote's keys, Android goes
 * through everything on it many times a second: what takes the focus must be one thing to it, not one with its parts. The
 * modifier is the same as long as the words are: another would have Android go through everything once more.
 */
@Composable
fun Modifier.saysAll(words: String): Modifier =
    then(remember(words) { Modifier.clearAndSetSemantics { contentDescription = words } })

/** The colour behind a button, which is white with the focus; without a colour of its own, null, the white fades in. */
@Composable
internal fun Remote.fill(rest: Color?): State<Color> =
    animateColorAsState(if (focused) SysColor.inverseSurface else rest ?: UNSEEN, Springs.fastEffects(), label = "button")

private val UNSEEN = SysColor.inverseSurface.copy(alpha = 0f)

/** The colour of what stands on a button. */
internal fun Remote.content(rest: Color) = if (focused) SysColor.inverseOnSurface else rest

/** Draws what is behind a button: [rest] or white, with corners of [corner] that tighten to [pressed] while OK is down. */
@Composable
internal fun Modifier.container(remote: Remote, rest: Color?, corner: Dp, pressed: Dp): Modifier {
    val fill = remote.fill(rest)
    val round = animateDpAsState(if (remote.pressed) pressed else corner, Springs.fastSpatial(), label = "button's corners")
    return drawBehind {
        if (fill.value.alpha > 0f) drawRoundRect(fill.value, cornerRadius = CornerRadius(round.value.toPx().coerceAtLeast(0f)))
    }
}

/** The same for a row of a list, as tall as those are: deep red when it is the [chosen] one, and squarer. */
@Composable
internal fun Modifier.listRow(remote: Remote, chosen: Boolean): Modifier = container(
    remote,
    rest = if (chosen) SysColor.primaryContainer else null,
    corner = if (chosen) Corner.large else Size.listRow / 2,
    pressed = Corner.medium,
)
