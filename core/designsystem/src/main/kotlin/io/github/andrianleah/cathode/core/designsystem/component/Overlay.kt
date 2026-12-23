package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.focusGroup
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as PxSize
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.util.lerp
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.SysColor

// What the open rail and a question share: they stand over a page, which stays as it was, and keep the keys.

/**
 * What they stand on: the [showing] scrim over the whole page, and from the left a black that fades into it, which has
 * come [opening] of the way to [end]. Both go from 0 to 1.
 */
internal fun DrawScope.drawGround(end: Dp, opening: Float, showing: Float) {
    if (showing > 0f) drawRect(SysColor.scrim, alpha = showing.coerceAtMost(1f))
    val fade = Size.railFade.toPx()
    val edge = lerp(-fade, end.toPx(), opening)
    if (edge > 0f) drawRect(SysColor.surface, size = PxSize(edge, size.height))
    if (edge > -fade) {
        val brush = Brush.horizontalGradient(
            0f to SysColor.surface,
            0.5f to SysColor.surface.copy(alpha = 0.6f),
            1f to SysColor.surface.copy(alpha = 0f),
            startX = edge,
            endX = edge + fade,
        )
        drawRect(brush, Offset(edge, 0f), PxSize(fade, size.height))
    }
}

/** No key takes the focus out of it: it leaves only when someone asks for it elsewhere. */
internal fun Modifier.keepingFocus() =
    focusProperties { onExit = { if (requestedFocusDirection in BY_KEY) cancelFocusChange() } }.focusGroup()

private val BY_KEY = setOf(FocusDirection.Left, FocusDirection.Right, FocusDirection.Up, FocusDirection.Down)

/** Animations that cross the screen end within a px of where they go. */
internal const val FINE = 0.001f
