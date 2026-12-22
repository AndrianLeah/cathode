package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Constraints
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.designsystem.token.Type
import io.github.andrianleah.cathode.core.model.Badge
import kotlin.math.roundToInt

/**
 * The times under a [SeekBar]: where you are on the left and how long the video is on the right, or LIVE when [live]. With
 * [handle], where you are stands in a white pill under the handle, with the name of the marked [part] it is in.
 * [positionMs] is composed again only when what it says changes. A length of 0 is not known, and not shown.
 */
@Composable
fun SeekTimes(
    positionMs: () -> Long,
    durationMs: Long,
    handle: Boolean,
    live: Boolean,
    modifier: Modifier = Modifier,
    part: String? = null,
) {
    Layout(
        modifier = modifier.height(Space.step12),
        content = {
            Position(positionMs, handle, part)
            if (live) BadgePill(Badge.Live, Modifier.testTag("length"))
            else if (durationMs > 0) ExactText(formatTime(durationMs), Type.labelLarge, SysColor.onSurface, Modifier.testTag("length"))
        },
    ) { measurables, constraints ->
        val texts = measurables.map { it.measure(Constraints(maxWidth = constraints.maxWidth)) }
        val position = texts.first()
        val length = texts.getOrNull(1)
        layout(constraints.maxWidth, constraints.maxHeight) {
            var x = 0
            if (handle) {
                val at = if (durationMs > 0) positionMs().toFloat() / durationMs else 0f
                val middle = handleMiddle(at, constraints.maxWidth.toFloat())
                x = (middle - position.width / 2f).roundToInt().coerceIn(0, constraints.maxWidth - position.width)
            }
            position.place(x, (constraints.maxHeight - position.height) / 2)
            // The pill takes the length's place when it comes to it, rather than lie on half of it.
            if (length != null && x + position.width + Space.step4.roundToPx() <= constraints.maxWidth - length.width) {
                length.place(constraints.maxWidth - length.width, (constraints.maxHeight - length.height) / 2)
            }
        }
    }
}

@Composable
private fun Position(positionMs: () -> Long, handle: Boolean, part: String?) {
    val current by rememberUpdatedState(positionMs)
    val time by remember { derivedStateOf { formatTime(current()) } }
    if (!handle) return ExactText(time, Type.labelLarge, SysColor.onSurface, Modifier.testTag("position"))
    Box(
        modifier = Modifier
            .testTag("position")
            .height(Space.step12)
            .background(SysColor.inverseSurface, CircleShape)
            .padding(horizontal = Space.step4),
        contentAlignment = Alignment.Center,
    ) {
        ExactText(if (part == null) time else "$time · $part", Type.labelLargeEmphasized, SysColor.inverseOnSurface)
    }
}

/** A time as short as it can be said: "0:07", "11:06", "3:42:18". */
fun formatTime(ms: Long): String {
    val seconds = ms.coerceAtLeast(0) / 1000
    val hours = seconds / 3600
    val minutes = seconds / 60 % 60
    val rest = "${two(minutes)}:${two(seconds % 60)}"
    return if (hours > 0) "$hours:$rest" else rest.removePrefix("0")
}

private fun two(digits: Long) = digits.toString().padStart(2, '0')
