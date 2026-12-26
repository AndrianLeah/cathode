package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.designsystem.token.Type
import io.github.andrianleah.cathode.core.model.Badge
import kotlin.math.roundToInt

/**
 * The times under a [SeekBar]: where you are on the left and how long the video is on the right, or LIVE when [live].
 * [positionMs] is composed again only when what it says changes. A length of 0 is not known, and not shown.
 */
@Composable
fun SeekTimes(positionMs: () -> Long, durationMs: Long, live: Boolean, modifier: Modifier = Modifier) =
    Row(modifier.fillMaxWidth().height(Space.step12), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Position(positionMs)
        Length(durationMs, live)
    }

/**
 * A [SeekBar], or what holds one, on one line with its times: where you are, the [bar] from [inset] to [inset], and how
 * long the video is, or LIVE when [live]. With [handle], where you are stands in a white pill under the handle, outside
 * these bounds, with the name of the marked [part] it is in, and its place on the left stays empty. The times are as in
 * [SeekTimes].
 */
@Composable
fun BarBetweenTimes(
    inset: Dp,
    positionMs: () -> Long,
    durationMs: Long,
    handle: Boolean,
    live: Boolean,
    modifier: Modifier = Modifier,
    part: String? = null,
    bar: @Composable () -> Unit,
) {
    Layout(
        modifier = modifier.fillMaxWidth().height(Size.seekHandleHeight),
        content = {
            bar()
            if (handle) Pill(positionMs, part) else Position(positionMs)
            Length(durationMs, live)
        },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val start = inset.roundToPx()
        val line = measurables[0].measure(Constraints.fixed(width - 2 * start, height))
        val position = measurables[1].measure(Constraints(maxWidth = width))
        val length = measurables.getOrNull(2)?.measure(Constraints(maxWidth = width))
        layout(width, height) {
            line.place(start, 0)
            length?.place(width - length.width, (height - length.height) / 2)
            if (handle) {
                val at = if (durationMs > 0) positionMs().toFloat() / durationMs else 0f
                val middle = start + handleMiddle(at, line.width.toFloat())
                val x = (middle - position.width / 2f).roundToInt().coerceIn(0, width - position.width)
                position.place(x, height + Space.step1.roundToPx())
            } else {
                position.place(0, (height - position.height) / 2)
            }
        }
    }
}

/**
 * How far from its sides the bar of a [BarBetweenTimes] begins and ends: as far as the longest time of the video needs,
 * whatever its digits are, or LIVE when it is [live], and a little more. So the bar never moves as the time goes by, and
 * this is composed again only when [longestMs] takes another digit.
 */
@Composable
fun rememberBarInset(longestMs: () -> Long, live: Boolean): Dp {
    val longest by rememberUpdatedState(longestMs)
    val form by remember { derivedStateOf { formatTime(longest()).replace(ANY_DIGIT, "0") } }
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val density = LocalDensity.current
    val badge = if (live) Badge.Live.label() else null
    return remember(form, badge, measurer, density) {
        val digits = measurer.measure(DIGITS, Type.labelLarge)
        val widest = DIGITS[DIGITS.indices.maxBy { digits.getBoundingBox(it).width }]
        val time = measurer.measure(form.replace('0', widest), Type.labelLarge).size.width
        val word = badge?.let { measurer.measure(it, Type.labelMedium).size.width }
        with(density) { maxOf(time.toDp(), if (word == null) 0.dp else word.toDp() + Space.step4 * 2) + Space.step8 }
    }
}

private const val DIGITS = "0123456789"
private val ANY_DIGIT = Regex("\\d")

@Composable
private fun Position(positionMs: () -> Long) =
    ExactText(rememberTime(positionMs), Type.labelLarge, SysColor.onSurface, Modifier.testTag("position"))

@Composable
private fun Pill(positionMs: () -> Long, part: String?) {
    val time = rememberTime(positionMs)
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

@Composable
private fun rememberTime(positionMs: () -> Long): String {
    val current by rememberUpdatedState(positionMs)
    val time by remember { derivedStateOf { formatTime(current()) } }
    return time
}

@Composable
private fun Length(durationMs: Long, live: Boolean) {
    if (live) BadgePill(Badge.Live, Modifier.testTag("length"))
    else if (durationMs > 0) ExactText(formatTime(durationMs), Type.labelLarge, SysColor.onSurface, Modifier.testTag("length"))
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
