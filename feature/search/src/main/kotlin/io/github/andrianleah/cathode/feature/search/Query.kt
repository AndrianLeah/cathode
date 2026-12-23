package io.github.andrianleah.cathode.feature.search

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as DrawnSize
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.designsystem.token.Type

/** The sizes of what you search for, the first that fits; past the last one its start fades out. */
internal val SIZES = listOf(Type.displayLargeEmphasized, Type.displayMediumEmphasized, Type.displaySmallEmphasized)

/** How tall the headline is, whatever the size of its words. */
internal val queryHeight = SIZES.first().lineHeight.value.dp

/** What you search for, large, and while you type a [caret] after it: with nothing typed, that and "Search" in grey. */
@Composable
internal fun Query(words: String, caret: Boolean, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val name = stringResource(R.string.search)
    val spoken = words.ifEmpty { name }
    Spacer(
        modifier
            .fillMaxWidth()
            .height(queryHeight)
            .semantics {
                text = AnnotatedString(spoken)
                heading()
            }
            .drawWithCache {
                val caretSize = DrawnSize(Size.caret.toPx(), Size.caretHeight.toPx())
                val gap = Space.step3.toPx()
                val room = size.width - gap - caretSize.width
                // One after the other: most words fit at once.
                val drawn = SIZES.asSequence().map { measurer.measure(spoken, it, softWrap = false, maxLines = 1) }
                    .run { firstOrNull { it.size.width <= room } ?: last() }
                val top = (size.height - drawn.size.height) / 2
                val hidden = (drawn.size.width - room).coerceAtLeast(0f)
                val start = Brush.horizontalGradient(
                    listOf(SysColor.onSurface.copy(alpha = 0f), SysColor.onSurface), hidden, hidden + Space.step24.toPx(),
                )
                onDrawBehind {
                    when {
                        words.isEmpty() -> drawText(drawn, SysColor.onSurfaceVariant, Offset(Space.step6.toPx(), top))
                        hidden > 0f -> drawText(drawn, start, Offset(-hidden, top))
                        else -> drawText(drawn, SysColor.onSurface, Offset(0f, top))
                    }
                    if (caret) drawRoundRect(
                        SysColor.primary,
                        Offset(if (words.isEmpty()) 0f else drawn.size.width - hidden + gap, (size.height - caretSize.height) / 2),
                        caretSize,
                        CornerRadius(caretSize.width / 2),
                    )
                }
            },
    )
}
