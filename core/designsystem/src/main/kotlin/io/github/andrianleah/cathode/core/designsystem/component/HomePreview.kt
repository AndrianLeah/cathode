package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.andrianleah.cathode.core.designsystem.token.Corner
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import androidx.compose.ui.geometry.Size as Area

/** Cards of one size on the small Home, and how far one row of them is from the next. */
private enum class SmallCards(val width: Dp, val height: Dp, val step: Dp) {
    Default(93.dp, 52.5.dp, 108.dp),
    Compact(71.dp, 40.dp, 88.dp),
}

// Where the small Home has what is on it: its rail and its two rows.
private val RAIL_START = 13.dp
private val RAIL_TOP = 42.dp
private val RAIL_STEP = 21.dp
private const val PLACES = 6
private const val HOME = 1
private val ROWS_START = 33.dp
private val ROWS_TOP = 15.dp
private val TITLE_WIDTHS = listOf(95.dp, 75.dp)
private val TITLE_HEIGHT = Space.step3
private val CARDS_TOP = Space.step7
private val GAP = 7.5.dp
private val WORDS_HEIGHT = 5.dp

/** How much of its card's width the words under it take. */
private const val WORDS = 0.72f

/** How much larger the card with the focus is. */
private const val GROWN = 1.08f

/** What a setting makes of Home, small: [cards] in a row, four of Compact home's or three, and one more cut by the edge. */
@Composable
fun HomePreview(cards: Int, modifier: Modifier = Modifier) {
    val size = if (cards < 4) SmallCards.Default else SmallCards.Compact
    Spacer(
        modifier.size(Size.previewWidth, Size.previewHeight).clip(SCREEN).drawBehind {
            repeat(PLACES) { place ->
                val color = if (place == HOME) SysColor.primaryContainer else SysColor.surfaceContainerHigh
                bar(color, RAIL_START.toPx(), (RAIL_TOP + RAIL_STEP * place).toPx(), Space.step4.toPx(), Space.step4)
            }
            TITLE_WIDTHS.forEachIndexed { row, title -> row(size, cards, title, ROWS_TOP + size.step * row, focused = row == 0) }
            val line = Space.step1.toPx()
            drawRoundRect(
                SysColor.outlineVariant, Offset(line / 2, line / 2), Area(this.size.width - line, this.size.height - line),
                CornerRadius(Corner.extraLarge.toPx() - line / 2), Stroke(line),
            )
        },
    )
}

private val SCREEN = RoundedCornerShape(Corner.extraLarge)

/** A row's title and its cards, the first of which has the focus in the [focused] one. */
private fun DrawScope.row(cards: SmallCards, count: Int, title: Dp, top: Dp, focused: Boolean) {
    var start = ROWS_START.toPx()
    bar(if (focused) SysColor.outline else SysColor.surfaceContainerHigh, start, top.toPx(), title.toPx(), TITLE_HEIGHT)
    repeat(count + 1) { index ->
        val here = focused && index == 0
        val card = Area(cards.width.toPx(), cards.height.toPx()) * if (here) GROWN else 1f
        val at = Offset(start, (top + CARDS_TOP).toPx())
        drawRoundRect(if (here) SysColor.inverseSurface else SysColor.surfaceContainerHigh, at, card, CornerRadius(Corner.medium.toPx()))
        bar(SysColor.surfaceContainerHigh, start, at.y + card.height + Space.step3.toPx(), cards.width.toPx() * WORDS, WORDS_HEIGHT)
        start += card.width + GAP.toPx()
    }
}

/** What stands for a line of words, or, as wide as it is tall, for an icon. */
private fun DrawScope.bar(color: Color, x: Float, y: Float, width: Float, height: Dp) =
    drawRoundRect(color, Offset(x, y), Area(width, height.toPx()), CornerRadius(height.toPx() / 2))
