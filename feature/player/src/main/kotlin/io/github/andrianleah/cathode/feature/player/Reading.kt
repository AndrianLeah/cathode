package io.github.andrianleah.cathode.feature.player

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import io.github.andrianleah.cathode.core.designsystem.component.fadingAtEnds
import io.github.andrianleah.cathode.core.designsystem.token.Springs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A step of what is read, in lines of its text. */
internal const val LINES_A_STEP = 3

/** How far what is taller than its room is scrolled, by steps of [step] px. */
@Stable
internal class Reading(private val step: Float, private val scope: CoroutineScope) {
    private val motion = Animatable(0f)
    private var target = 0f

    /** How far there is to scroll, known once it is laid out: 0 when all of it fits. */
    var end by mutableFloatStateOf(0f)
        private set

    /** Only for layers and for what is drawn: it changes with every frame of a step. */
    val offset: Float get() = motion.value

    /** One step further [down], or back; false when it is at that end already. */
    fun step(down: Boolean): Boolean {
        val to = (target + if (down) step else -step).coerceIn(0f, end)
        if (to == target) return false
        target = to
        val speed = motion.velocity // Read before the new motion stops the old one, which clears it.
        scope.launch(start = CoroutineStart.UNDISPATCHED) { motion.animateTo(to, Springs.defaultSpatial(), speed) }
        return true
    }

    /** It is [content] px tall, in a room of [room]. */
    fun measured(content: Int, room: Int) {
        end = (content - room).coerceAtLeast(0).toFloat()
        if (target <= end) return
        target = end
        scope.launch(start = CoroutineStart.UNDISPATCHED) { motion.snapTo(end) }
    }
}

/** For what is read in [style]. */
@Composable
internal fun rememberReading(style: TextStyle): Reading {
    val scope = rememberCoroutineScope()
    val step = with(LocalDensity.current) { style.lineHeight.toPx() } * LINES_A_STEP
    return remember(step) { Reading(step, scope) }
}

/** [content] as far as [reading] has come, fading where it goes on. A step moves one layer, and lays out nothing. */
@Composable
internal fun Read(reading: Reading, modifier: Modifier = Modifier, content: @Composable () -> Unit) = Layout(
    content, modifier.clipToBounds().fadingAtEnds(before = { reading.offset }, after = { reading.end - reading.offset }),
) { measurables, room ->
    val all = measurables.single().measure(room.copy(minHeight = 0, maxHeight = Constraints.Infinity))
    reading.measured(all.height, room.maxHeight)
    layout(room.maxWidth, room.maxHeight) { all.placeWithLayer(0, 0) { translationY = -reading.offset } }
}

/**
 * A text of any length, [width] wide, laid out away from the main thread: ten thousand letters would hold up what moves.
 * It takes its room once it is there.
 */
@Composable
internal fun LongText(text: String, style: TextStyle, color: Color, width: Dp, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val density = LocalDensity.current
    val laidOut by produceState<TextLayoutResult?>(null, text, style, width, density) {
        val room = Constraints.fixedWidth(with(density) { width.roundToPx() })
        value = withContext(Dispatchers.Default) { measurer.measure(text, style.copy(textDirection = TextDirection.Content), constraints = room) }
    }
    val height = with(density) { (laidOut?.size?.height ?: 0).toDp() }
    Spacer(modifier.size(width, height).drawBehind { laidOut?.let { drawText(it, color) } })
}
