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
import androidx.compose.ui.semantics.clearAndSetSemantics
import io.github.andrianleah.cathode.core.designsystem.token.Springs
import kotlinx.coroutines.delay

/** Two of the 255 steps of a colour: nobody sees it, but with less Android would draw nothing. */
private const val FAINTEST = 2 / 255f

/** One step less than full, for which Android has other programs than for what fades. */
private const val STRONGEST = 254 / 255f

/** How long what is ready is drawn at its faintest: until the pictures in it are there, too. */
private const val FAINT_MS = 1_000L

/**
 * [content] for what is [shown]. When that is null it fades as it last was, and then nothing of it shows. Each thing in
 * it fades by itself, which spares the TV a picture of the whole; so what overlaps does not go in one.
 *
 * What is [ahead] is made while nothing is shown, so that it is only put in its place when called for: until then it is
 * composed and measured, but nobody sees it, the focus does not find it and an accessibility service does not hear of it.
 * Once made it is drawn too, at its faintest: the first time that an app draws a kind of shape or picture, Android gets a
 * program for it ready, for up to a tenth of a second on the Shield, and all that moves would stand still meanwhile.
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
    var faint by remember { mutableStateOf(false) }
    LaunchedEffect(ahead != null) {
        faint = ahead != null
        delay(FAINT_MS)
        faint = false
    }
    val now = shown ?: last.value.takeIf { there } ?: ahead ?: return
    val called by rememberUpdatedState(shown != null)
    val fading = Modifier.layout { measurable, constraints ->
        val whole = measurable.measure(constraints)
        layout(whole.width, whole.height) {
            if (called || there || faint) whole.placeWithLayer(0, 0) {
                this.alpha = alpha.value.coerceIn(if (faint) FAINTEST else 0f, STRONGEST)
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
        }
    }
    val unheard = if (faint && shown == null && !there) Modifier.clearAndSetSemantics {} else Modifier
    Box(modifier.then(fading).then(unheard)) { content(now) }
}

/** The same for what is only there or not. */
@Composable
internal fun Fading(
    shown: Boolean, modifier: Modifier = Modifier, ahead: Boolean = false, content: @Composable BoxScope.() -> Unit,
) = Fading(Unit.takeIf { shown }, modifier, ahead = Unit.takeIf { ahead }) { content() }

/** Written and read as the screen is composed, and so no state. */
private class Last<T>(var value: T?)
