package io.github.andrianleah.cathode.core.designsystem.component

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.Springs
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.designsystem.token.Type

/** One of a question's answers. */
data class Choice(val label: String, val onChoose: () -> Unit)

/**
 * Asks before something that cannot be taken back, over the page, which gets no key meanwhile. The focus starts on
 * [first], the answer that changes nothing; Back is [onDismiss].
 */
@Composable
fun Question(
    title: String, body: String, first: Choice, second: Choice, onDismiss: () -> Unit, modifier: Modifier = Modifier,
) {
    var there by remember { mutableStateOf(false) }
    val target = if (there) 1f else 0f
    val opening = animateFloatAsState(target, Springs.defaultSpatial(), FINE, "question")
    val showing = animateFloatAsState(target, Springs.defaultEffects(), FINE, "question's words")
    val start = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        there = true
        start.requestFocus()
    }
    BackHandler(onBack = onDismiss)
    Box(
        modifier
            .fillMaxSize()
            .drawBehind { drawGround(Space.pageStart + Size.dialog, opening.value, showing.value) }
            .padding(start = Space.pageStart)
            .graphicsLayer { alpha = showing.value.coerceIn(0f, 1f) }
            .keepingFocus(),
        Alignment.CenterStart,
    ) {
        Column(Modifier.width(Size.dialog), Arrangement.spacedBy(Space.step6)) {
            ExactText(title, Type.headlineLargeEmphasized, SysColor.onSurface, maxLines = Int.MAX_VALUE)
            ExactText(body, Type.bodyMedium, SysColor.onSurfaceVariant, maxLines = Int.MAX_VALUE)
            Row(Modifier.padding(top = Space.step6), Arrangement.spacedBy(Space.step4)) {
                TextButton(first.label, first.onChoose, Modifier.focusRequester(start))
                TextButton(second.label, second.onChoose)
            }
        }
    }
}
