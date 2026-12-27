package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import io.github.andrianleah.cathode.core.designsystem.token.Corner

// What a card does whose picture grows from its corner, and whose words under it give way to larger ones. How large it is
// now is read only while drawing, so nothing is composed or measured again while it moves.

/** A card's picture at rest, as large as it gets, and beside the one that has grown, when that takes some of its room. */
internal class PictureSizes(
    val width: Dp,
    val height: Dp,
    val grownWidth: Dp,
    val grownHeight: Dp,
    val squeezedWidth: Dp = width,
    val squeezedHeight: Dp = height,
)

/** How far a card's picture has [grown], or has been [squeezed], each from 0 to 1. */
internal class Growth(val sizes: PictureSizes, val grown: () -> Float, private val squeezed: () -> Float = { 0f }) {
    fun width(density: Density) = density.now(sizes.width, sizes.grownWidth, sizes.squeezedWidth)
    fun height(density: Density) = density.now(sizes.height, sizes.grownHeight, sizes.squeezedHeight)

    // Added up, so that three cards of a row whose sizes change together keep the same room between them.
    private fun Density.now(rest: Dp, large: Dp, small: Dp) =
        rest.toPx() + (large - rest).toPx() * grown() + (small - rest).toPx() * squeezed()
}

/** From the card's corner, as large as it says whatever room the card has. */
internal fun Modifier.free(width: Dp, height: Dp) = wrapContentSize(Alignment.TopStart, unbounded = true).size(width, height)

/** The picture itself, laid out as large as it gets and drawn as large as it is. */
@Composable
internal fun Modifier.growing(growth: Growth): Modifier {
    val corners = remember(growth) { GrowingCorners(growth) }
    return free(growth.sizes.grownWidth, growth.sizes.grownHeight).graphicsLayer {
        // By the size it is laid out at, not by the layer's own, which is 0 until the picture is measured: this may be read before.
        scaleX = growth.width(this) / growth.sizes.grownWidth.roundToPx()
        scaleY = growth.height(this) / growth.sizes.grownHeight.roundToPx()
        transformOrigin = TransformOrigin(0f, 0f)
        clip = true
        shape = corners
    }
}

/**
 * A growing picture's corners, one shape whatever their size: Compose takes a layer that clips to another shape for a page
 * that has changed, and with a service on that reads the screen goes through all of it again, at every frame.
 */
private class GrowingCorners(private val growth: Growth) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = with(density) {
        // Drawn larger than it shows, so that the corners come out right once scaled.
        val radius = lerp(Corner.medium.toPx(), Corner.cardPicture.toPx(), growth.grown()) * size.width / growth.width(this)
        Outline.Rounded(RoundRect(size.toRect(), CornerRadius(radius)))
    }
}

/** The most a card grows as another comes to rest beside it, a little past its place: too little to dress up for. */
private const val PASSING = 0.05f

/**
 * Whether what only a grown card has must be there: composing it for all of them would hold the page still, and so would
 * composing it for each one [passedBy] a held key.
 */
@Composable
internal fun rememberGrowing(grown: () -> Float, passedBy: () -> Boolean = { false }): State<Boolean> {
    val current by rememberUpdatedState(grown)
    return remember(passedBy) { derivedStateOf { current() > PASSING && !passedBy() } }
}

/** Where the words at rest are gone and the larger ones begin to show, so that the two are never read together. */
private const val HANDOVER = 0.4f

/**
 * The words of a card in one of their two looks, [below] the picture and [inset] from its sides, which they follow. Those
 * at rest take the width of a squeezed card when they are [narrow].
 */
@Composable
internal fun WordsUnder(
    growth: Growth,
    large: Boolean,
    below: Dp,
    modifier: Modifier = Modifier,
    inset: Dp = 0.dp,
    narrow: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val sizes = growth.sizes
    val picture = if (large) sizes.grownHeight else sizes.height
    val width = if (large) sizes.grownWidth else if (narrow) sizes.squeezedWidth else sizes.width
    Column(
        Modifier
            .wrapContentSize(Alignment.TopStart, unbounded = true)
            .offset(inset, picture + below)
            .width(width - inset * 2)
            .faded({ growth.grown().let { if (large) (it - HANDOVER) / (1f - HANDOVER) else 1f - it / HANDOVER } }) {
                translationY = growth.height(this) - picture.toPx()
            }
            .then(modifier),
        content = content,
    )
}
