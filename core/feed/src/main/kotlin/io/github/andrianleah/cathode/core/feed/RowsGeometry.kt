package io.github.andrianleah.cathode.core.feed

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.util.lerp
import io.github.andrianleah.cathode.core.designsystem.component.cardHeight
import io.github.andrianleah.cathode.core.designsystem.component.cardWidth
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.Type
import kotlin.math.floor

// Where the rows of a page and the cards of a row stand, in px. Each length is rounded as the lists round it, so what is
// worked out here and what they lay out never drift apart.

/** How much wider the card with the focus is: the ones after it move aside by this. */
internal val growth: Dp = Size.cardWidthFocused - Size.cardWidth

/** What the row keeps free after its last card at rest: the page's margin, and room for that card to grow. */
internal val rowEnd: Dp = Space.playerSide + growth

/** What a title takes when its row has the focus. */
internal val titleHeight: Dp = Dp(Type.headlineLargeEmphasized.lineHeight.value)

/** From the bottom of a card with the focus to the next row's title, had that the focus too. */
private val underCard: Dp =
    Space.rowGap - Space.focusInsetBottom - (titleHeight - Dp(Type.titleLarge.lineHeight.value))

/** From one card of a row to the next. */
internal fun Density.cardStep(): Float = (cardWidth.roundToPx() + Space.cardGap.roundToPx()).toFloat()

/**
 * How far a row of [count] cards is scrolled when the focus is on the card at [focused]: not at all for the first two,
 * then so that the card stands in the second place, but never further than its last card needs. The first card stands
 * [start] from the screen's side.
 */
internal fun Density.rowScroll(focused: Int, count: Int, start: Dp = Space.pageStart): Float {
    val room = PAGE_WIDTH.roundToPx() - start.roundToPx()
    val furthest = (count - 1) * cardStep() + cardWidth.roundToPx() + rowEnd.roundToPx() - room
    return ((focused - 1) * cardStep()).coerceAtMost(furthest).coerceAtLeast(0f)
}

/** From one row to the next: the title, the cards and what is between them. */
internal fun Density.rowHeight(hasWave: Boolean): Float =
    (titleHeight + Space.rowTitle + cardHeight(hasWave) + underCard).roundToPx().toFloat()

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
