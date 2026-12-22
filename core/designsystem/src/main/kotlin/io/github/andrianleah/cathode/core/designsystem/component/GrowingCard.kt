package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import io.github.andrianleah.cathode.core.designsystem.token.Corner

// What a card does whose picture grows from its corner, and whose words under it give way to larger ones. How much it has
// grown, from 0 to 1, is read only while drawing, so nothing is composed or measured again while it moves.

/** A card's picture at rest, and as large as it gets. */
internal class PictureSizes(val width: Dp, val height: Dp, val grownWidth: Dp, val grownHeight: Dp) {
    fun width(density: Density, grown: Float) = with(density) { lerp(width.toPx(), grownWidth.toPx(), grown) }
    fun height(density: Density, grown: Float) = with(density) { lerp(height.toPx(), grownHeight.toPx(), grown) }
}

/** From the card's corner, as large as it says whatever room the card has. */
internal fun Modifier.free(width: Dp, height: Dp) = wrapContentSize(Alignment.TopStart, unbounded = true).size(width, height)

/** The picture itself, laid out as large as it gets and drawn as large as it is. */
internal fun Modifier.growing(sizes: PictureSizes, grown: () -> Float) = free(sizes.grownWidth, sizes.grownHeight).graphicsLayer {
    scaleX = sizes.width(this, grown()) / size.width
    scaleY = sizes.height(this, grown()) / size.height
    transformOrigin = TransformOrigin(0f, 0f)
    clip = true
    // Drawn larger than it shows, so that the corners come out right once scaled.
    shape = RoundedCornerShape(lerp(Corner.medium.toPx(), Corner.cardPicture.toPx(), grown()) / scaleX)
}

/** The most a card grows as another comes to rest beside it, a little past its place: too little to dress up for. */
private const val PASSING = 0.05f

/** Whether what only a grown card has must be there: composing it for all of them would hold the page still. */
@Composable
internal fun rememberGrowing(grown: () -> Float): State<Boolean> {
    val current by rememberUpdatedState(grown)
    return remember { derivedStateOf { current() > PASSING } }
}

/** Where the words at rest are gone and the larger ones begin to show, so that the two are never read together. */
private const val HANDOVER = 0.4f

/** The words of a card in one of their two looks, [below] the picture and [inset] from its sides, which they follow. */
@Composable
internal fun WordsUnder(
    sizes: PictureSizes,
    large: Boolean,
    below: Dp,
    grown: () -> Float,
    modifier: Modifier = Modifier,
    inset: Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val picture = if (large) sizes.grownHeight else sizes.height
    Column(
        Modifier
            .wrapContentSize(Alignment.TopStart, unbounded = true)
            .offset(inset, picture + below)
            .width((if (large) sizes.grownWidth else sizes.width) - inset * 2)
            .graphicsLayer {
                val shown = if (large) (grown() - HANDOVER) / (1f - HANDOVER) else 1f - grown() / HANDOVER
                alpha = shown.coerceIn(0f, 1f)
                translationY = sizes.height(this, grown()) - picture.toPx()
                compositingStrategy = CompositingStrategy.ModulateAlpha // Nothing in it overlaps.
            }
            .then(modifier),
        content = content,
    )
}
