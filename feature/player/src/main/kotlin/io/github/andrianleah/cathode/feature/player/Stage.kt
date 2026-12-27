package io.github.andrianleah.cathode.feature.player

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.util.lerp
import io.github.andrianleah.cathode.core.designsystem.component.Fading
import io.github.andrianleah.cathode.core.designsystem.token.Corner
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.Springs
import io.github.andrianleah.cathode.core.designsystem.token.SysColor

/**
 * The video, [aspect] times as wide as it is high: on the whole screen, or small in a corner while there is something
 * [beside] it. One layer moves it all the way, with what lies [over] it: a video on a surface of its own follows, and is
 * neither composed nor measured again. In the room it leaves come [caption] on it, [under] it, and the [pane].
 */
@Composable
internal fun <T : Any> Stage(
    beside: T?,
    aspect: Float,
    video: @Composable (Modifier) -> Unit,
    over: @Composable () -> Unit,
    caption: @Composable BoxScope.() -> Unit,
    under: @Composable () -> Unit,
    pane: @Composable (T) -> Unit,
) {
    val away by animateFloatAsState(if (beside != null) 1f else 0f, Springs.slowSpatial(), label = "stage")
    Box(
        Modifier.fillMaxSize().graphicsLayer {
            transformOrigin = TransformOrigin(0f, 0f)
            scaleX = stageScale(size.width, away)
            scaleY = scaleX
            translationX = Space.stage.toPx() * away
            translationY = Space.stageTop.toPx() * away
        },
        Alignment.Center,
    ) {
        Box(Modifier.aspectRatio(aspect)) {
            video(Modifier.matchParentSize())
            RoundCorners(Modifier.matchParentSize()) { away }
        }
        over()
    }
    Fading(beside, spring = Springs.slowEffects()) {
        Box(Modifier.offset(Space.stage, Space.stageTop).size(Size.stageWidth, Size.stageHeight)) { caption() }
        Box(Modifier.offset(Space.stage, Space.stageTop + Size.stageHeight + Space.step6).width(Size.stageWidth)) { under() }
        Box(Modifier.offset(Space.stage + Size.stageWidth + Space.stage, Space.stageTop).size(Size.pane, Size.paneHeight)) { pane(it) }
    }
}

/** How large it is drawn on a [screen] that wide: 0 before it is measured, when a layer may be read already. */
private fun Density.stageScale(screen: Float, away: Float) =
    if (screen > 0f) lerp(1f, Size.stageWidth.toPx() / screen, away) else 1f

/**
 * Black over the video's corners, rounder the further it is [away]: a surface of its own cannot be clipped. It is a line
 * around the video, thick enough to fill what is outside its round corners, and never less than the pixel a surface, which
 * goes by whole ones, may have past its edge.
 *
 * Not a path as large as the video: Android would paint one anew for each frame, and the Shield stood still for it. And
 * it is drawn around a video on the whole screen, too, where nobody sees it: the first time takes long (see [Fading]).
 */
@Composable
private fun RoundCorners(modifier: Modifier, away: () -> Float) = Spacer(
    modifier.drawBehind {
        val at = away().coerceIn(0f, 1f)
        val screen = Size.player.toPx() + 2 * Space.playerSide.toPx()
        val pixel = 1 / stageScale(screen, at)
        val round = Corner.extraLarge.toPx() * at * pixel
        val thick = round / 2 + 2 * pixel // More than √2 - 1 of its inside's round, so it reaches the square's corner.
        val middle = size.toRect().inflate(thick / 2)
        drawRoundRect(SysColor.surface, middle.topLeft, middle.size, CornerRadius(round + thick / 2), Stroke(thick))
    },
)
