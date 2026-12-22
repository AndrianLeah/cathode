package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import io.github.andrianleah.cathode.core.designsystem.token.CathodeColor
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import androidx.compose.ui.geometry.Size as Area

/** How much of a video was watched, from 0 to 1, along the bottom edge of its picture. */
@Composable
fun WatchedBar(watched: Float, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().height(Size.bar)) {
        val seen = size.width * watched.coerceIn(0f, 1f)
        fun part(color: Color, from: Float, to: Float) {
            if (to > from) drawRoundRect(color, Offset(from, 0f), Area(to - from, size.height), CornerRadius(size.height / 2))
        }
        part(SysColor.primary, 0f, seen)
        part(CathodeColor.track, seen + Size.progressGap.toPx(), size.width)
    }
}

/** The wave is as tall as it swings. */
internal val waveHeight = Size.progressAmplitude * 2 + Size.progressThickness

/** The same on the card with the focus: Material's wave, standing still. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WatchedWave(watched: Float, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val stroke = remember(density) {
        Stroke(with(density) { Size.progressThickness.toPx() }, cap = StrokeCap.Round)
    }
    LinearWavyProgressIndicator(
        progress = { watched },
        modifier = modifier.fillMaxWidth().height(waveHeight),
        color = SysColor.primary,
        trackColor = CathodeColor.track,
        stroke = stroke,
        trackStroke = stroke,
        gapSize = Size.progressGap,
        stopSize = 0.dp,
        wavelength = Size.progressWavelength,
        waveSpeed = 0.dp,
    )
}
