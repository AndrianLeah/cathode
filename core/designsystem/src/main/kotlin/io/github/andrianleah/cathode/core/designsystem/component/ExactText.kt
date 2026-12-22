package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight

/**
 * Text whose every line takes exactly its style's line height. Android makes a line taller when its letters need more
 * (Korean, Thai, Arabic, or simply large text), which would push down whatever is under it. Text over [maxLines] ends
 * in "…".
 */
@Composable
fun ExactText(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier, maxLines: Int = 1) {
    val laidOut = remember { LaidOut() }
    BasicText(
        text = text,
        modifier = modifier.layout { measurable, constraints ->
            val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
            val height = constraints.constrainHeight(laidOut.lines * style.lineHeight.roundToPx())
            layout(placeable.width, height) { placeable.place(0, (height - placeable.height) / 2) }
        },
        style = style,
        color = { color },
        onTextLayout = { laidOut.lines = it.lineCount },
        overflow = TextOverflow.Ellipsis,
        maxLines = maxLines,
    )
}

/** How many lines the text took: written while it is measured and read right after, so no state is needed. */
private class LaidOut {
    var lines = 1
}
