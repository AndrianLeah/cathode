package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventHandler
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.Springs
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.designsystem.token.Type

/** One of a question's answers. */
data class Choice(val label: String, val onChoose: () -> Unit)

/**
 * Back is [onBack], whatever uses it on the page under this. A BackHandler would lose it to one that arrives there later,
 * with a list that has loaded.
 */
@Composable
private fun BackBeforeAll(onBack: () -> Unit) {
    val back by rememberUpdatedState(onBack)
    val dispatcher = checkNotNull(LocalNavigationEventDispatcherOwner.current).navigationEventDispatcher
    DisposableEffect(dispatcher) {
        val handler = object : NavigationEventHandler<NavigationEventInfo>(NavigationEventInfo.None, true) {
            override fun onBackCompleted() = back()
        }
        dispatcher.addHandler(handler, NavigationEventDispatcher.PRIORITY_OVERLAY)
        onDispose { handler.remove() }
    }
}

/** As many lines of a question's text as fit on the screen, with its title and its answers. */
private const val MOST_LINES = 18

/**
 * Asks something over the page, which gets no key meanwhile. The focus starts on [first], the answer that changes nothing
 * or undoes nothing, and does so again when the question goes on to another [title]; Back is [onDismiss]. While what was
 * asked for is on its way, [progress] is how much of it has come, from 0 to 1: it is read as the question is drawn. There
 * may be a single answer, or for a while none: the place of the first then stays empty, and keeps the focus.
 */
@Composable
fun Question(
    title: String, body: String, first: Choice?, second: Choice?, onDismiss: () -> Unit, modifier: Modifier = Modifier,
    progress: (() -> Float)? = null,
) {
    var there by remember { mutableStateOf(false) }
    val target = if (there) 1f else 0f
    val opening = animateFloatAsState(target, Springs.defaultSpatial(), FINE, "question")
    val showing = animateFloatAsState(target, Springs.defaultEffects(), FINE, "question's words")
    val start = remember { FocusRequester() }
    LaunchedEffect(Unit) { there = true }
    LaunchedEffect(title, first == null) { start.requestFocus() }
    BackBeforeAll(onDismiss)
    Box(
        modifier
            .fillMaxSize()
            .drawBehind { drawGround(Space.pageStart + Size.dialog, opening.value, showing.value) }
            .padding(start = Space.pageStart)
            .faded(showing::value)
            .keepingFocus(),
        Alignment.CenterStart,
    ) {
        Column(Modifier.width(Size.dialog), Arrangement.spacedBy(Space.step6)) {
            ExactText(title, Type.headlineLargeEmphasized, SysColor.onSurface, maxLines = Int.MAX_VALUE)
            if (progress != null || body.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(Space.step4)) {
                    if (progress != null) Wave(progress)
                    if (body.isNotEmpty()) ExactText(body, Type.bodyMedium, SysColor.onSurfaceVariant, maxLines = MOST_LINES)
                }
            }
            Row(Modifier.padding(top = Space.step6), Arrangement.spacedBy(Space.step4)) {
                if (first != null) {
                    TextButton(first.label, first.onChoose, Modifier.focusRequester(start))
                } else {
                    Spacer(Modifier.size(Size.buttonSmall).focusRequester(start).focusable().saysAll(title))
                }
                if (second != null) TextButton(second.label, second.onChoose)
            }
        }
    }
}

/** The seek bar's own wave and track, without a handle and as tall as they are. */
@Composable
private fun Wave(progress: () -> Float) = SeekBar(
    progress, loaded = { 0f }, edges = emptyList(), marks = emptyList(), handle = false,
    Modifier.fillMaxWidth().height(Size.seekAmplitude * 2 + Size.seekThickness),
)
