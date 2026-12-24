package io.github.andrianleah.cathode.core.feed

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.util.lerp
import io.github.andrianleah.cathode.core.designsystem.component.CardSize
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.Type
import kotlin.math.floor

// Where the rows of a page and the cards of a row stand, in px. Each length is rounded as the lists round it, so what is
// worked out here and what they lay out never drift apart.

/**
 * The cards of a row, across: each [card] wide and [gap] from the next, the first one [start] from the screen's side. The
 * one you are on is wider by [growth]. The two nearest to it are each narrower by [squeeze], and those after it move aside
 * by what they do not give.
 */
@Immutable
data class StripSizes(val card: Dp, val growth: Dp, val gap: Dp, val start: Dp, val squeeze: Dp = Dp(0f)) {
    /** Whether any card gets narrower at all. */
    internal val narrows: Boolean get() = squeeze > Dp(0f)

    /** What the row keeps free after its last card at rest: the page's margin, and the room that card needs to grow. */
    internal val end: Dp get() = Space.playerSide + growth - squeeze * 2
}

/** The sizes of a row of videos of this [size], on a page that starts at [start]. */
internal fun videoSizes(size: CardSize, start: Dp) = StripSizes(size.width, size.growth, Space.cardGap, start, size.squeeze)

/** What a title takes when its row has the focus. */
internal val titleHeight: Dp = Dp(Type.headlineLargeEmphasized.lineHeight.value)

/** From the top of a row with a title to its cards. */
val cardsTop: Dp = titleHeight + Space.rowTitle

/** From the bottom of a card with the focus to the next row's title, had that the focus too. */
private val underCard: Dp =
    Space.rowGap - Space.focusInsetBottom - (titleHeight - Dp(Type.titleLarge.lineHeight.value))

/** From one card of a row to the next. */
internal fun Density.cardStep(sizes: StripSizes): Float = (sizes.card.roundToPx() + sizes.gap.roundToPx()).toFloat()

/**
 * How far a row of [count] cards is scrolled when the focus is on the card at [focused]: not at all for the first two,
 * then so that the card stands in the second place, but never further than its last card needs.
 */
internal fun Density.rowScroll(focused: Int, count: Int, sizes: StripSizes): Float {
    val room = PAGE_WIDTH.roundToPx() - sizes.start.roundToPx()
    val furthest = (count - 1) * cardStep(sizes) + sizes.card.roundToPx() + sizes.end.roundToPx() - room
    return ((focused - 1) * cardStep(sizes)).coerceAtMost(furthest).coerceAtLeast(0f)
}

/**
 * How many of a row's [count] cards that stand before the one at [card] are narrower when the focus is on the one at
 * [focused]: the two nearest to that one are, which are the card on either side of it, or at an end the next two.
 */
internal fun narrowBefore(card: Int, focused: Int, count: Int): Int {
    val first = (focused - 1).coerceAtMost(count - 3).coerceAtLeast(0) // Of the three that share their room.
    val before = (card.coerceAtMost(count) - first).coerceIn(0, 3)
    return if (focused < card) before - 1 else before
}

/** From one row to the next: the title if it has one, the cards and what is between them. */
internal fun Density.rowHeight(size: CardSize, hasWave: Boolean, hasTitle: Boolean = true): Float =
    ((if (hasTitle) cardsTop else Dp(0f)) + size.height(hasWave) + underCard).roundToPx().toFloat()

/** How far the page is scrolled when the focus is on the row at [focused]: that row stands at its top. */
internal fun pageScroll(focused: Int, heights: List<Float>): Float {
    var before = 0f
    for (row in 0 until focused.coerceAtMost(heights.size)) before += heights[row]
    return before
}

/** What [value] gives at [place], in proportion between the two of [count] places it is between. */
internal inline fun between(place: Float, count: Int, value: (Int) -> Float): Float {
    val inside = place.coerceIn(0f, (count - 1).coerceAtLeast(0).toFloat())
    val before = floor(inside).toInt()
    return if (inside == before.toFloat()) value(before) else lerp(value(before), value(before + 1), inside - before)
}

/** A TV's page, as wide as the drawings: Android gives every TV 960 dp. */
private val PAGE_WIDTH = Dp(960f)
