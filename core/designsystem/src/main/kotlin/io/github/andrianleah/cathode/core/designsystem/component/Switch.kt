package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.lerp
import io.github.andrianleah.cathode.core.designsystem.R
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Springs
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import androidx.compose.ui.geometry.Size as Area

/**
 * Whether something is [on], at the end of its row, whose colour it does not take. It only shows it: the focus is the
 * row's, and so is OK. Material's own would bring a focus and nodes of its own.
 */
@Composable
internal fun Switch(on: Boolean, modifier: Modifier = Modifier) {
    val across = animateFloatAsState(if (on) 1f else 0f, Springs.fastSpatial(), label = "switch's handle")
    val track = toward(if (on) SysColor.primary else SysColor.surfaceContainerHighest)
    val edge = toward(if (on) SysColor.primary else SysColor.outline)
    val handle = toward(if (on) SysColor.onPrimary else SysColor.outline)
    val check = painterResource(R.drawable.symbol_check)
    val checkInk = ColorFilter.tint(SysColor.primary)
    Spacer(
        modifier.size(Size.switchTrackWidth, Size.switchTrackHeight).drawBehind {
            val line = Size.switchOutline.toPx()
            drawRoundRect(track.value, cornerRadius = CornerRadius(size.height / 2))
            drawRoundRect(
                edge.value, Offset(line / 2, line / 2), Area(size.width - line, size.height - line),
                CornerRadius((size.height - line) / 2), Stroke(line),
            )
            // At either end it is as far from that end as from the track's sides.
            val middle = Offset(size.height / 2 + (size.width - size.height) * across.value, size.height / 2)
            drawCircle(handle.value, lerp(Size.switchHandleOff, Size.switchHandleOn, across.value).toPx() / 2, middle)
            if (across.value > 0f) {
                val side = Size.switchIcon.toPx()
                translate(middle.x - side / 2, middle.y - side / 2) {
                    with(check) { draw(Area(side, side), across.value.coerceAtMost(1f), checkInk) }
                }
            }
        },
    )
}

@Composable
private fun toward(color: Color): State<Color> = animateColorAsState(color, Springs.fastEffects(), label = "switch")
