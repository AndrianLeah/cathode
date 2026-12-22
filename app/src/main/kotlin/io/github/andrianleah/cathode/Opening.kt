package io.github.andrianleah.cathode

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.andrianleah.cathode.core.designsystem.token.Light
import io.github.andrianleah.cathode.core.designsystem.token.Motion
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import kotlin.math.roundToInt

internal data class OpeningFrame(val stretch: Float, val reveal: Float, val light: Float)

private fun smooth(value: Float): Float {
    val t = value.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

internal fun openingFrame(ms: Float): OpeningFrame {
    val stretch = smooth(ms / Motion.openingLine)
    val reveal = smooth((ms - Motion.openingLine) / (Motion.openingScreen - Motion.openingLine))
    return OpeningFrame(stretch, reveal, 1f - smooth((reveal - 0.58f) / 0.42f))
}

/** The live screen already has focus. Only the two black curtains and their lit edges move. */
@Composable
internal fun Opening() {
    var finished by remember { mutableStateOf(false) }
    if (finished) return
    val time = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        time.animateTo(Motion.openingScreen.toFloat(), tween(Motion.openingScreen, easing = LinearEasing))
        finished = true
    }
    val glow = ImageBitmap.imageResource(R.drawable.phosphor)
    Canvas(Modifier.fillMaxSize()) {
        val (stretch, reveal, light) = openingFrame(time.value)
        val gap = center.y * reveal
        val curtain = Size(size.width, center.y - gap)
        drawRect(SysColor.background, size = curtain)
        drawRect(SysColor.background, topLeft = Offset(0f, center.y + gap), size = curtain)

        // At time zero these are the 10dp point and 64dp halo of opening_point.xml.
        val halfWidth = 5.dp.toPx() + center.x * stretch
        val radius = (5f - 3.7f * stretch).dp.toPx()
        val haloWidth = 32.dp.toPx() + center.x * 1.35f * stretch
        val haloHeight = (32f + 35f * reveal).dp.toPx()
        fun edge(y: Float) {
            drawImage(
                glow,
                dstOffset = IntOffset((center.x - haloWidth).roundToInt(), (y - haloHeight).roundToInt()),
                dstSize = IntSize((haloWidth * 2).roundToInt(), (haloHeight * 2).roundToInt()),
                alpha = 0.71f * light,
                blendMode = BlendMode.Plus,
            )
            drawRoundRect(
                color = Light.hot,
                topLeft = Offset(center.x - halfWidth, y - radius),
                size = Size(2 * halfWidth, 2 * radius),
                cornerRadius = CornerRadius(radius),
                alpha = light,
            )
        }
        edge(center.y - gap)
        if (gap > 0f) edge(center.y + gap)
    }
}
