package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer

/**
 * As strong as [alpha] says, from 0 to 1; past those it is all or nothing. Each thing in it fades by itself: Android's own
 * way is to draw them on a picture apart, new at each frame, and the Shield is slow at that. So what overlaps in it is
 * seen through what is over it, for as long as it fades. [layer] is what else its layer does.
 */
fun Modifier.faded(alpha: () -> Float, layer: GraphicsLayerScope.() -> Unit = {}): Modifier = graphicsLayer {
    this.alpha = alpha().coerceIn(0f, 1f)
    compositingStrategy = CompositingStrategy.ModulateAlpha
    layer()
}
