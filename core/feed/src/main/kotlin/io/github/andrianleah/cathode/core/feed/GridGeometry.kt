package io.github.andrianleah.cathode.core.feed

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import io.github.andrianleah.cathode.core.designsystem.component.CardSize
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.Type
import io.github.andrianleah.cathode.core.model.Video
import io.github.andrianleah.cathode.core.model.VideoRow

// Where the videos of a grid stand, in px, three to a line. Each length is rounded as the list rounds it.

internal const val COLUMNS = 3

/** From the screen's side to the videos beside a column of lists. */
internal val gridStart: Dp = Space.pageStart + Size.column + Space.cardGap

/** Up to three [videos], the first of them the one at [first] among all; the first line of a section has its [title]. */
internal class GridLine(val first: Int, val videos: List<Video>, val title: String?) {
    val hasWave = videos.any { it.watched != null }
}

/** The lines of [sections], each section on lines of its own. */
internal fun gridLines(sections: List<VideoRow>): List<GridLine> = buildList {
    var first = 0
    for (section in sections) section.videos.chunked(COLUMNS).forEachIndexed { index, videos ->
        add(GridLine(first, videos, section.title.takeIf { index == 0 && it.isNotEmpty() }))
        first += videos.size
    }
}

/** The line that has the video at [index]. Every frame of a move asks for it, and a list may have thousands of lines. */
internal fun List<GridLine>.lineOf(index: Int): Int {
    var from = 0
    var to = lastIndex
    while (from < to) {
        val middle = (from + to + 1) / 2
        if (this[middle].first <= index) from = middle else to = middle - 1
    }
    return from
}

/** From one card of a line to the next. */
internal fun Density.columnStep(): Int = CardSize.Compact.width.roundToPx() + Space.cardGap.roundToPx()

/** What a title keeps free of the line before, for the size it has when its line has the focus. */
private val titleReach: Dp = titleHeight - Dp(Type.titleLarge.lineHeight.value)

/** From the top of a line to its cards. A title reaches up into the gap over it, unless its line is the first. */
internal fun Density.lineLead(lines: List<GridLine>, line: Int): Int = when {
    lines[line].title == null -> 0
    line == 0 -> cardsTop.roundToPx()
    else -> (cardsTop - titleReach).roundToPx()
}

/** From one line to the next. */
internal fun Density.lineHeight(lines: List<GridLine>, line: Int): Int =
    lineLead(lines, line) + (CardSize.Compact.restHeight + Space.gridGap).roundToPx()

/** How far the grid is scrolled when the focus is on the line at [line], whose top is at [top]: its title shows whole. */
internal fun Density.gridScroll(lines: List<GridLine>, line: Int, top: Float): Float =
    if (line == 0 || lines[line].title == null) top else top - titleReach.roundToPx()
