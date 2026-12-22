package io.github.andrianleah.cathode.core.designsystem.component

import androidx.collection.FloatFloatPair
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.star
import io.github.andrianleah.cathode.core.designsystem.R
import io.github.andrianleah.cathode.core.designsystem.token.CathodeColor
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Springs

/** Material's cookie of twelve lobes as the drawings have it; [between] says how far in the star it is made of goes. */
internal fun cookie(between: Float): RoundedPolygon {
    val star = RoundedPolygon.star(numVerticesPerRadius = 12, innerRadius = between, rounding = CornerRounding(0.5f))
    val reach = star.calculateBounds(approximate = false).max()
    return star.transformed { x, y -> FloatFloatPair(x / reach, y / reach) }
}

/** The cookie at rest, and with the deeper lobes it has while pressed. */
private val COOKIE = Morph(cookie(between = 0.845f), cookie(between = 0.63f))

/** The player's hero, and the one button with something behind it over a video. [description] says what OK does. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PlayButton(playing: Boolean, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val remote = rememberRemote()
    val fill = remote.fill(CathodeColor.videoButton)
    val pressed = animateFloatAsState(if (remote.pressed) 1f else 0f, Springs.fastSpatial(), label = "play's lobes")
    Box(
        modifier = modifier
            .semantics { contentDescription = description }
            .button(remote, onClick = onClick)
            .size(Size.buttonPlay)
            .drawWithCache {
                val path = Path()
                val whole = Matrix().apply {
                    translate(size.width / 2, size.height / 2)
                    scale(size.width / 2, size.height / 2)
                }
                onDrawBehind {
                    COOKIE.toPath(pressed.value, path)
                    path.transform(whole)
                    drawPath(path, fill.value)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(if (playing) R.drawable.symbol_pause_filled else R.drawable.symbol_play_arrow_filled),
            contentDescription = null,
            modifier = Modifier.size(Size.iconTransport),
            tint = remote.content(CathodeColor.onVideo),
        )
    }
}
