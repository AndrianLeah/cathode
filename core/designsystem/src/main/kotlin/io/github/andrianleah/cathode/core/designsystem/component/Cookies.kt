package io.github.andrianleah.cathode.core.designsystem.component

import androidx.collection.FloatFloatPair
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.star

// Material's scalloped shapes, standing with a lobe on top. They reach 1 from their middle, so that they can turn on it.

/** A cookie of so many [lobes]; [between] says how far in the star it is made of goes between two. */
internal fun cookie(lobes: Int, between: Float): RoundedPolygon {
    val star = RoundedPolygon.star(numVerticesPerRadius = lobes, innerRadius = between, rounding = CornerRounding(0.5f))
    val reach = star.calculateBounds(approximate = false).max()
    return star.transformed { x, y -> FloatFloatPair(y / reach, -x / reach) }
}

/** An avatar's, for new videos and for the account with the focus: as deep as Material's Cookie9Sided. */
internal val COOKIE = cookie(lobes = 9, between = 0.8f)

/** Puts the shape in [path], in place of what is there. */
internal fun RoundedPolygon.outline(path: Path) {
    path.rewind()
    path.moveTo(cubics.first().anchor0X, cubics.first().anchor0Y)
    cubics.forEach { with(it) { path.cubicTo(control0X, control0Y, control1X, control1Y, anchor1X, anchor1Y) } }
    path.close()
}

/** Puts a shape that reaches 1 in the middle of [area], [reach] px large each way and turned by [degrees]. */
internal fun Path.stand(area: Size, reach: Float, degrees: Float = 0f) = transform(
    Matrix().apply {
        translate(area.width / 2, area.height / 2)
        rotateZ(degrees)
        scale(reach, reach)
    },
)

/**
 * Cuts what is drawn to the shape that [outline] puts in a path. It takes away what is around the shape, in a layer of
 * its own, because Android's own cut along a path leaves ragged edges.
 */
internal fun Modifier.cutTo(reach: DrawScope.() -> Float, degrees: () -> Float = { 0f }, outline: (Path) -> Unit) =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithCache {
        val shape = Path()
        val around = Path().apply { fillType = PathFillType.EvenOdd }
        onDrawWithContent {
            drawContent()
            outline(shape)
            shape.stand(size, reach(), degrees())
            around.rewind()
            around.addRect(size.toRect().inflate(1f))
            around.addPath(shape)
            drawPath(around, Color.Black, blendMode = BlendMode.Clear)
        }
    }
