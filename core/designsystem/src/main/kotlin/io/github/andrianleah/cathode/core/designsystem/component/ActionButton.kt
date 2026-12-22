package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import io.github.andrianleah.cathode.core.designsystem.token.Corner
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.Springs
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.designsystem.token.Type

/** A page's main action: red, white while it has the focus, its corners tightening while it is pressed. */
@Composable
fun ActionButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val source = remember { MutableInteractionSource() }
    // Not from the source: that one tells nothing to who starts listening after the focus has landed.
    var focused by remember { mutableStateOf(false) }
    val pressed by source.collectIsPressedAsState()
    val fill by animateColorAsState(
        if (focused) SysColor.inverseSurface else SysColor.primary, Springs.fastEffects(), label = "button",
    )
    val corner by animateDpAsState(
        if (pressed) Corner.small else Size.buttonSmall / 2, Springs.fastSpatial(), label = "button's corners",
    )
    Box(
        modifier = modifier
            .testTag("action")
            .onFocusChanged { focused = it.isFocused }
            .clickable(source, indication = null, role = Role.Button, onClick = onClick)
            .height(Size.buttonSmall)
            .background(fill, RoundedCornerShape(corner))
            .padding(horizontal = Space.step8),
        contentAlignment = Alignment.Center,
    ) {
        ExactText(
            text = label,
            style = if (focused) Type.labelLargeEmphasized else Type.labelLarge,
            color = if (focused) SysColor.inverseOnSurface else SysColor.onPrimary,
        )
    }
}
