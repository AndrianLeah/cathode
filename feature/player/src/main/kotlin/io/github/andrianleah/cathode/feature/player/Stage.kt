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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.util.lerp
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

private fun Density.stageScale(screen: Float, away: Float) = lerp(1f, Size.stageWidth.toPx() / screen, away)

/**
 * Black over the video's corners, rounder the further it is [away]: a surface of its own cannot be clipped. It goes by
 * whole pixels, so the black begins one before its edge.
 */
@Composable
private fun RoundCorners(modifier: Modifier, away: () -> Float) = Spacer(
    modifier.drawWithCache {
        val corners = Path().apply { fillType = PathFillType.EvenOdd }
        val screen = Size.player.toPx() + 2 * Space.playerSide.toPx()
        onDrawBehind {
            val at = away().coerceIn(0f, 1f)
            if (at == 0f) return@onDrawBehind
            val pixel = 1 / stageScale(screen, at)
            val round = Corner.extraLarge.toPx() * at * pixel
            corners.reset() // Not rewind(), which forgets how it is filled.
            corners.addRect(size.toRect().inflate(pixel))
            corners.addRoundRect(RoundRect(size.toRect(), CornerRadius(round)))
            drawPath(corners, SysColor.surface)
        }
    },
)
