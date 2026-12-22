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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.layout.layout
import io.github.andrianleah.cathode.core.designsystem.token.Springs

/**
 * [content] for what is [shown]. When that is null it fades as it last was, and then nothing of it shows. Each thing in
 * it fades by itself, which spares the TV a picture of the whole; so what overlaps does not go in one.
 *
 * What is [ahead] is made while nothing is shown, so that it is only put in its place when called for: until then it is
 * composed and measured, but nobody sees it, the focus does not find it and an accessibility service does not hear of it.
 */
@Composable
internal fun <T : Any> Fading(
    shown: T?,
    modifier: Modifier = Modifier,
    spring: AnimationSpec<Float> = Springs.defaultEffects(),
    ahead: T? = null,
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
    val now = shown ?: last.value.takeIf { there } ?: ahead ?: return
    val called by rememberUpdatedState(shown != null)
    val fading = Modifier.layout { measurable, constraints ->
        val whole = measurable.measure(constraints)
        layout(whole.width, whole.height) {
            if (called || there) whole.placeWithLayer(0, 0) {
                this.alpha = alpha.value.coerceIn(0f, 1f)
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
        }
    }
    Box(modifier.then(fading)) { content(now) }
}

/** The same for what is only there or not. */
@Composable
internal fun Fading(
    shown: Boolean, modifier: Modifier = Modifier, ahead: Boolean = false, content: @Composable BoxScope.() -> Unit,
) = Fading(Unit.takeIf { shown }, modifier, ahead = Unit.takeIf { ahead }) { content() }

/** Written and read as the screen is composed, and so no state. */
private class Last<T>(var value: T?)
