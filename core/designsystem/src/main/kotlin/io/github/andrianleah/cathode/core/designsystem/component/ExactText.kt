package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import kotlin.math.ceil

/**
 * Text whose every line takes exactly its style's line height. Android makes a line taller when its letters need more
 * (Korean, Thai, Arabic, or simply large text), which would push down whatever is under it. Text over [maxLines] ends
 * in "…". A text of several lines takes all the room it is given; with [hugsLines] only that of its longest line, which
 * its style has to centre. One that [shrinks] gets smaller instead of losing its end.
 */
@Composable
fun ExactText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    maxLines: Int = 1,
    hugsLines: Boolean = false,
    shrinks: Boolean = false,
) {
    // Asking for the layout makes Compose take the slower of its two ways to a text: only one of several lines needs it.
    val laidOut = if (maxLines > 1) remember { LaidOut() } else null
    BasicText(
        text = text,
        modifier = modifier.layout { measurable, constraints ->
            val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
            val height = constraints.constrainHeight((laidOut?.lines ?: 1) * style.lineHeight.roundToPx())
            val width = if (hugsLines) constraints.constrainWidth(laidOut?.width ?: placeable.width) else placeable.width
            layout(width, height) { placeable.place((width - placeable.width) / 2, (height - placeable.height) / 2) }
        },
        style = style,
        color = { color },
        onTextLayout = laidOut?.let { it::read },
        overflow = TextOverflow.Ellipsis,
        maxLines = maxLines,
        autoSize = if (shrinks) TextAutoSize.StepBased(maxFontSize = style.fontSize) else null,
    )
}

/** What a line of this style takes in [ExactText]. */
internal val TextStyle.line: Dp get() = lineHeight.value.dp

/** How many lines the text took, and how wide: written while it is measured and read right after, so no state is needed. */
private class LaidOut {
    var lines = 1
    var width = 0

    fun read(result: TextLayoutResult) {
        lines = result.lineCount
        width = (0 until lines).maxOf { ceil(result.getLineRight(it) - result.getLineLeft(it)).toInt() }
    }
}
