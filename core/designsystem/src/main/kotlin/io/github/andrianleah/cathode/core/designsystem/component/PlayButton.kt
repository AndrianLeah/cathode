package io.github.andrianleah.cathode.core.designsystem.component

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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.graphics.shapes.Morph
import io.github.andrianleah.cathode.core.designsystem.R
import io.github.andrianleah.cathode.core.designsystem.token.CathodeColor
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Springs

/** Material's cookie of twelve lobes as the drawings have it at rest, and with the deeper lobes it has while pressed. */
private val LOBES = Morph(cookie(lobes = 12, between = 0.845f), cookie(lobes = 12, between = 0.63f))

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
                onDrawBehind {
                    LOBES.toPath(pressed.value, path)
                    path.stand(size, reach = size.width / 2)
                    drawPath(path, fill.value)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(if (playing) R.drawable.symbol_pause_filled else R.drawable.symbol_play_arrow_filled),
            contentDescription = null,
            modifier = Modifier.size(Size.iconButtonMedium),
            tint = remote.content(CathodeColor.onVideo),
        )
    }
}
