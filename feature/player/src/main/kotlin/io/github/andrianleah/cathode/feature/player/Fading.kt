package io.github.andrianleah.cathode.feature.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import io.github.andrianleah.cathode.core.designsystem.token.Springs

/**
 * [content] for what is [shown]. When that is null it fades as it last was, and then nothing of it is left. Each thing in
 * it fades by itself, which spares the TV a picture of the whole; so what overlaps does not go in one.
 */
@Composable
internal fun <T : Any> Fading(
    shown: T?,
    modifier: Modifier = Modifier,
    spring: AnimationSpec<Float> = Springs.defaultEffects(),
    content: @Composable BoxScope.(T) -> Unit,
) {
    val alpha = remember { Animatable(0f) }
    val last = remember { Last(shown) }
    var there by remember { mutableStateOf(false) }
    if (shown != null) last.value = shown
    LaunchedEffect(shown != null) {
        if (shown != null) there = true
        alpha.animateTo(if (shown != null) 1f else 0f, spring)
        there = shown != null
    }
    val now = shown ?: last.value.takeIf { there } ?: return
    val fading = Modifier.graphicsLayer {
        this.alpha = alpha.value.coerceIn(0f, 1f)
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }
    Box(modifier.then(fading)) { content(now) }
}

/** The same for what is only there or not. */
@Composable
internal fun Fading(shown: Boolean, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) =
    Fading(if (shown) Unit else null, modifier) { content() }

/** Written and read as the screen is composed, and so no state. */
private class Last<T>(var value: T?)
