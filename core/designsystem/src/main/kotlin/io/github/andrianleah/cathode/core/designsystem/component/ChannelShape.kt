package io.github.andrianleah.cathode.core.designsystem.component

import androidx.collection.FloatFloatPair
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import androidx.graphics.shapes.RoundedPolygon
import io.github.andrianleah.cathode.core.designsystem.token.Type
import io.github.andrianleah.cathode.core.model.Channel
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** A channel's picture, in the channel's own shape; until it is there, the first letter of its name. */
@Composable
fun ChannelPicture(channel: Channel, size: Dp, modifier: Modifier = Modifier) =
    Portrait(channel.title, channel.pictureUrl, Type.displaySmall, modifier.size(size).cutTo(channelShape(channel.id)))

/** The one of Material's shapes that the channel with this [id] always has. */
internal fun channelShape(id: String): ChannelShape = SHAPES[id.hashCode().mod(SHAPES.size)]

/** A shape of so many equal [lobes], which can turn by one of them, and then stands as before. */
internal class ChannelShape(polygon: RoundedPolygon, private val lobes: Int) {
    private val polygon = polygon.transformed { x, y -> FloatFloatPair(x - polygon.centerX, y - polygon.centerY) }

    /** Points of its outline, x and y in turn, close enough together to say how far it reaches. */
    private val points: FloatArray by lazy(LazyThreadSafetyMode.NONE) {
        this.polygon.cubics.flatMap { with(it) { List(STEPS) { step ->
            val part = step / STEPS.toFloat()
            listOf(at(part, anchor0X, control0X, control1X, anchor1X), at(part, anchor0Y, control0Y, control1Y, anchor1Y))
        } } }.flatten().toFloatArray()
    }

    /**
     * Puts it in [path], in place of what is there, [turned] from one lobe, 0, to the next, 1. It reaches 1 from its
     * middle: a lobe that comes up while it turns makes it smaller, so that what it is cut from always holds it.
     */
    fun outline(path: Path, turned: Float) {
        val angle = turned * 2 * PI.toFloat() / lobes
        val (cos, sin) = cos(angle) to sin(angle)
        var (left, right) = 0f to 0f
        var (top, bottom) = 0f to 0f
        for (at in points.indices step 2) {
            val x = points[at] * cos - points[at + 1] * sin
            val y = points[at] * sin + points[at + 1] * cos
            left = minOf(left, x); right = maxOf(right, x)
            top = minOf(top, y); bottom = maxOf(bottom, y)
        }
        val reach = 2 / max(right - left, bottom - top)
        polygon.outline(path)
        path.transform(Matrix().apply {
            scale(reach, reach)
            translate(-(left + right) / 2, -(top + bottom) / 2)
            rotateZ(turned * 360 / lobes)
        })
    }
}

/** Cuts what is drawn to [shape], as large as it, [turned] from one lobe, 0, to the next, 1. */
internal fun Modifier.cutTo(shape: ChannelShape, turned: () -> Float = { 0f }) =
    cutTo(reach = { size.minDimension / 2 }, outline = { shape.outline(it, turned()) })

/** Where a curve is, [part] of the way along it. */
private fun at(part: Float, from: Float, one: Float, two: Float, to: Float): Float {
    val left = 1 - part
    return left * left * left * from + 3 * left * left * part * one + 3 * left * part * part * two + part * part * part * to
}

private const val STEPS = 6

/** The soft ones, which leave most of a picture. Not the cookie of nine: that is for new videos, and the account you are on. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val SHAPES = with(MaterialShapes) {
    listOf(
        ChannelShape(Cookie4Sided, lobes = 4),
        ChannelShape(Cookie6Sided, lobes = 6),
        ChannelShape(Cookie7Sided, lobes = 7),
        ChannelShape(Clover4Leaf, lobes = 4),
        ChannelShape(Clover8Leaf, lobes = 8),
    )
}
