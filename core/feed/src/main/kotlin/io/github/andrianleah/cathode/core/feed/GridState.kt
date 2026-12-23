package io.github.andrianleah.cathode.core.feed

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.Density
import io.github.andrianleah.cathode.core.designsystem.component.CardSize
import io.github.andrianleah.cathode.core.model.Video
import io.github.andrianleah.cathode.core.model.VideoRow
import kotlinx.coroutines.CoroutineScope
import kotlin.math.abs
import kotlin.math.floor

/** The state of a grid of videos, kept while the page is away and when the app has to stop. */
@Composable
fun rememberGridState(): GridState {
    val scope = rememberCoroutineScope()
    return rememberSaveable(saver = Saver(save = { it.wanted }, restore = { GridState(scope, it) })) { GridState(scope, 0) }
}

/**
 * Which video of a grid is the one you are on: known by its place among all, which never changes since videos only get
 * added after it. As in [RowsState], the grid draws what this says and not where Android's focus is; but unlike rows a
 * grid shows it only while it has the focus, since the column beside it says which list it is.
 */
@Stable
class GridState internal constructor(private val scope: CoroutineScope, active: Int) {
    /** The video you are on, or were on when the focus left. */
    var active by mutableIntStateOf(active)
        private set

    /** The video to come back to: the active one, unless it is still on its way. */
    internal var wanted = active
        private set

    internal var lines by mutableStateOf(emptyList<GridLine>())
        private set
    internal val activeLine: Int get() = lineOf(active)

    internal val key = HeldKey(scope)

    /** The focus is to go to the active card, as soon as that is there to take it. */
    internal var focusOwed by mutableStateOf(false)
        private set

    /** Whether the grid shows the focus; [attention] goes from one to the other. */
    internal var attentive by mutableStateOf(false)
        private set
    internal var list = LazyListState()
        private set

    /** The column that Up and Down keep to, over lines too short to have it. */
    private var column = 0
    private var shown: List<VideoRow>? = null
    private lateinit var density: Density
    private var tops = FloatArray(0)
    private var down = Cursor(0)
    private var across = Cursor(0)
    private var attention = Cursor(0)
    private val requesters = mutableMapOf<Int, FocusRequester>()

    /** Those of the cards and lines that are composed, the only ones told: a list may have thousands. */
    internal val cardLooks = mutableSetOf<GridCardLook>()
    internal val lineLooks = mutableSetOf<LineLook>()

    internal val video: Video? get() = lines.getOrNull(activeLine)?.run { videos.getOrNull(active - first) }

    /** Gives the focus to the active card, now if it is there to take it, else when it comes. */
    fun requestFocus() {
        focusOwed = true
        attend(true)
        requesters[active]?.requestFocus()
    }

    /** The focus is elsewhere, and no card is to take it any more. */
    internal fun letGo() {
        focusOwed = false
        attend(false)
    }

    /** Whether Android's focus is in the grid. It also goes while the card that had it is far behind a held key. */
    internal fun onFocus(inside: Boolean) = attend(inside || focusOwed)

    /** Takes note of what the grid shows now, before it is laid out; [takesFocus] only counts as it first shows. */
    internal fun fit(sections: List<VideoRow>, density: Density, takesFocus: Boolean) {
        if (sections === shown) return
        val starts = shown == null
        val before = if (starts) 0f else scrollOf(activeLine)
        shown = sections
        this.density = density
        lines = gridLines(sections)
        tops = FloatArray(lines.size + 1)
        for (line in lines.indices) tops[line + 1] = tops[line] + density.lineHeight(lines, line)
        val nearest = wanted.coerceIn(0, (lines.lastOrNull()?.run { first + videos.lastIndex } ?: 0))
        val scroll = if (lines.isEmpty()) 0f else scrollOf(lineOf(nearest))
        if (starts) {
            attentive = takesFocus
            focusOwed = takesFocus
            attention = Cursor(if (takesFocus) 1 else 0)
            list = LazyListState(itemAt(scroll), (scroll - tops[itemAt(scroll)]).toInt())
        } else if (nearest != active || scroll != before) {
            list.requestScrollToItem(itemAt(scroll), (scroll - tops[itemAt(scroll)]).toInt())
        } else {
            return
        }
        active = nearest
        column = columnOf(nearest)
        down = Cursor(activeLine)
        across = Cursor(column)
        show()
    }

    /** Moves by one place, with a key that may be [held]; false when there is none that way. */
    internal fun move(linesDown: Int, right: Int, held: Boolean = false): Boolean {
        if (right != 0) {
            val to = active + right
            if (to < 0 || video == null || lineOf(to) != activeLine || to - lines[activeLine].first > lines[activeLine].videos.lastIndex) return false
            column = columnOf(to)
            moveTo(to)
        } else {
            val line = lines.getOrNull(activeLine + linesDown) ?: return false
            key.moved(held)
            moveTo(line.first + column.coerceAtMost(line.videos.lastIndex))
        }
        return true
    }

    /** Where Android's focus went: it is no longer owed, and if something else moved it the grid follows. */
    internal fun onFocused(index: Int) {
        if (index == active) {
            focusOwed = false
        } else if (!focusOwed) {
            column = columnOf(index)
            moveTo(index)
        }
    }

    internal fun requester(index: Int): FocusRequester = requesters.getOrPut(index) { FocusRequester() }

    internal fun lead(line: Int): Int = density.lineLead(lines, line)

    internal fun height(line: Int): Int = (tops[line + 1] - tops[line]).toInt()

    /** How the card at [index] looks, for as long as it is composed. */
    @Composable
    internal fun cardLook(index: Int): GridCardLook = told(remember(this, index) { GridCardLook(index) }, cardLooks, ::show)

    /** How the line at [line] stands, for as long as it is composed. */
    @Composable
    internal fun lineLook(line: Int): LineLook = told(remember(this, line) { LineLook(line) }, lineLooks, ::show)

    @Composable
    private fun <T : Any> told(look: T, looks: MutableSet<T>, show: (T) -> Unit): T {
        DisposableEffect(look) {
            Snapshot.withoutReadObservation { show(look) }
            looks += look
            onDispose { looks -= look }
        }
        return look
    }

    private fun lineOf(index: Int): Int = lines.lineOf(index)

    private fun columnOf(index: Int): Int = index - (lines.getOrNull(lineOf(index))?.first ?: 0)

    private fun scrollOf(line: Int): Float = density.gridScroll(lines, line, tops[line])

    private fun itemAt(scroll: Float): Int = tops.indexOfLast { it <= scroll }.coerceIn(0, lines.size)

    private fun attend(on: Boolean) {
        if (on == attentive) return
        attentive = on
        attention.go(if (on) 1 else 0, scope, ::show)
    }

    private fun moveTo(index: Int) {
        val line = activeLine
        val before = columnOf(active)
        active = index
        wanted = index
        focusOwed = true
        if (columnOf(index) != before) across.go(columnOf(index), scope, ::show)
        if (activeLine != line) down.go(activeLine, scope) {
            list.scrollTo(between(down.value, lines.size, ::scrollOf), before = tops[list.firstVisibleItemIndex])
            show()
        }
    }

    /** Tells the lines and the cards how they look, now that the focus has moved. */
    private fun show() = Snapshot.withoutReadObservation {
        cardLooks.forEach(::show)
        lineLooks.forEach(::show)
    }

    private fun show(look: LineLook) {
        look.lower = lower(look.line)
    }

    private fun show(look: GridCardLook) {
        val line = lineOf(look.index)
        val share = down.nearness(line) * attention.nearness(1)
        // Never past the ends, where the three would no longer add up to the same width.
        val place = across.value.coerceIn(0f, COLUMNS - 1f)
        fun focus(column: Int) = share * (1f - abs(place - column)).coerceAtLeast(0f)
        val column = look.index - (lines.getOrNull(line)?.first ?: 0)
        look.focus = focus(column)
        look.squeeze = share - look.focus
        var aside = 0f
        with(density) {
            for (before in 0 until column) {
                aside += CardSize.Compact.growth.toPx() * focus(before) - CardSize.Compact.squeeze.toPx() * (share - focus(before))
            }
        }
        look.aside = aside
    }

    /** How much lower the line at [line] stands than at rest: the lines over it that have some of the focus are taller. */
    private fun lower(line: Int): Float {
        val over = floor(down.value).toInt()
        return (over..over + 1).sumOf { at ->
            val taller = lines.getOrNull(at)?.takeIf { at < line } ?: return@sumOf 0.0
            (with(density) { CardSize.Compact.lower(taller.hasWave).toPx() } * down.nearness(at) * attention.nearness(1)).toDouble()
        }.toFloat()
    }
}

/**
 * How the card at [index] of a grid looks while the focus moves, each heard only when it changes, as with [CardLook]: how
 * much of the focus it has, how much of its width it gives to the one that has it, both from 0 to 1, and how far aside it
 * stands.
 */
@Stable
internal class GridCardLook(val index: Int) {
    var focus by mutableFloatStateOf(0f)
    var squeeze by mutableFloatStateOf(0f)
    var aside by mutableFloatStateOf(0f)
}

/** How much lower than at rest the line at [line] stands, in px. */
@Stable
internal class LineLook(val line: Int) {
    var lower by mutableFloatStateOf(0f)
}
