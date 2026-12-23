package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import io.github.andrianleah.cathode.core.designsystem.R
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Springs
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import kotlinx.coroutines.flow.collectLatest

/** How large the shape behind is when nobody speaks: a rim around the one before it. */
private const val QUIET = 0.8f

/**
 * Cathode listens: [title] says so, or what it has understood, and [hint] what you may say, whose room stays when it is
 * gone. The shape behind the microphone swells with how loud it is, [level] from 0 to 1.
 */
@Composable
fun Listening(level: () -> Float, title: String, hint: String?, modifier: Modifier = Modifier) =
    Said(title, hint, modifier, sign = { ListeningSign(level) })

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ListeningSign(level: () -> Float) {
    val swell = remember { Animatable(level()) }
    LaunchedEffect(Unit) { snapshotFlow(level).collectLatest { swell.animateTo(it, Springs.defaultSpatial()) } }
    val shape = MaterialShapes.Cookie12Sided.toShape()
    Box(Modifier.size(Size.messageShape), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer {
                    scaleX = QUIET + (1 - QUIET) * swell.value
                    scaleY = scaleX
                    // As a picture that Android scales: a path this large would be drawn anew at each size.
                    compositingStrategy = CompositingStrategy.Offscreen
                }
                .testTag("swell")
                .background(SysColor.primaryContainer, shape),
        )
        Box(Modifier.size(Size.listening).background(SysColor.primary, shape), contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.symbol_mic_filled), contentDescription = null, Modifier.size(Size.iconMessage), SysColor.onPrimary)
        }
    }
}
