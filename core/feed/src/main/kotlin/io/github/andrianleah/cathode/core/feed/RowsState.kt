package io.github.andrianleah.cathode.core.feed

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import io.github.andrianleah.cathode.core.model.VideoRow
import kotlinx.coroutines.CoroutineScope
import kotlin.math.roundToInt

/** The state of a page of rows, kept while the page is away and when the app has to stop. */
@Composable
fun rememberRowsState(): RowsState {
    val scope = rememberCoroutineScope()
    return rememberSaveable(saver = listSaver(save = { it.save() }, restore = { RowsState(scope, it) })) {
        RowsState(scope, emptyList())
    }
}

/**
 * Which card of a page of rows is the one you are on. It is known by its place, row and card, which never changes since
 * rows and videos only get added after it. The pages draw what this says, not where Android's focus is: the card you
 * left keeps its look while the rail is open, and a held key runs ahead of the cards that take the focus as they come.
 */
@Stable
class RowsState internal constructor(private val scope: CoroutineScope, saved: List<Int>) {
    /** The row you are on. */
    var activeRow by mutableIntStateOf(saved.firstOrNull() ?: 0)
        private set

    /** Whether you are on the first card of the first row. */
    val atStart: Boolean get() = activeRow == 0 && activeCard(0) == 0

    /** The focus is to go to the active card, as soon as that is there to take it. */
    internal var focusOwed by mutableStateOf(false)
        private set

    /** Whether Android's focus is in the rows. */
    internal var hasFocus = false

    private var savedCards by mutableStateOf(saved.drop(1))

    /** The row to come back to: the active one, unless it is still on its way. */
    private var wantedRow = activeRow
    private val rows = mutableStateListOf<RowState>() // Those who ask where you are hear when the rows come and go.
    private lateinit var density: Density
    private var vertical by mutableStateOf(Cursor(activeRow))

    /** Whether the rows show the focus and take it, once they have shown; [attention] goes from one to the other. */
    private var awake: Boolean? = null
    private var attention by mutableStateOf(Cursor(1))
    internal var list = LazyListState()
        private set

    /** The card you are on in [row], or were on when you left it. */
    fun activeCard(row: Int): Int = rows.getOrNull(row)?.active ?: savedCards.getOrElse(row) { 0 }

    /** Goes to the first card of the first row, there to be when the rows are still on their way. */
    fun toStart() = if (rows.isEmpty()) forget() else moveTo(0, 0)

    /** Gives the focus to the active card, now if it is there to take it, else when it comes; not while the rows rest. */
    fun requestFocus() {
        if (awake == false) return
        focusOwed = true
        rows.getOrNull(activeRow)?.run { requester(active).requestFocus() }
    }

    /** Starts again from the first card: the rows that come next are others. */
    internal fun forget() {
        savedCards = emptyList()
        rows.clear()
        activeRow = 0
        wantedRow = 0
        focusOwed = false
    }

    internal fun save(): List<Int> = listOf(wantedRow) + rows.map { it.active } + savedCards.drop(rows.size)

    internal fun row(row: Int): RowState = rows[row]

    internal fun isActive(row: Int, card: Int): Boolean = row == activeRow && card == rows.getOrNull(row)?.active

    /** Shows the focus, or lets it go: the card you are on stays the one you are on. */
    internal fun wake(awake: Boolean) {
        if (awake == this.awake) return
        this.awake = awake
        if (!awake) focusOwed = false
        attention.go(if (awake) 1 else 0, scope, ::showFocus)
    }

    /**
     * Takes note of what the page shows now, before it is laid out. Should there be less than before, it starts again.
     * [start] and [resting] are those of [VideoRows], and here only for the first time it shows.
     */
    internal fun fit(shown: List<VideoRow>, density: Density, start: Dp, resting: Boolean) {
        this.density = density
        val less = rows.withIndex().any { (index, row) -> row.count > (shown.getOrNull(index)?.videos?.size ?: 0) }
        if (less) {
            savedCards = rows.map { it.active }
            rows.clear()
        }
        val starts = rows.isEmpty()
        if (awake == null) {
            awake = !resting
            attention = Cursor(if (resting) 0 else 1)
        }
        shown.forEachIndexed { index, row ->
            val known = rows.getOrNull(index)
            if (known != null) known.count = row.videos.size
            else rows += RowState(savedCards.getOrElse(index) { 0 }, row, density, start)
        }
        val nearest = wantedRow.coerceIn(0, rows.lastIndex.coerceAtLeast(0))
        if (starts) list = LazyListState(firstVisibleItemIndex = nearest)
        else if (nearest != activeRow) list.requestScrollToItem(nearest)
        else return
        activeRow = nearest
        vertical = Cursor(nearest)
        showFocus()
        if (hasFocus && awake == true) focusOwed = true
    }

    /** Moves by one place; false when there is none that way. */
    internal fun move(rowsDown: Int = 0, cardsRight: Int = 0): Boolean {
        val row = activeRow + rowsDown
        if (row !in rows.indices) return false
        val card = rows[row].active + cardsRight
        if (card !in 0 until rows[row].count) return false
        moveTo(row, card)
        return true
    }

    /** Where Android's focus went: it is no longer owed, and if something else moved it the page follows. */
    internal fun onFocused(row: Int, card: Int) {
        if (isActive(row, card)) focusOwed = false else if (!focusOwed) moveTo(row, card)
    }

    private fun moveTo(row: Int, card: Int) {
        if (row !in rows.indices) return
        val elsewhere = row != activeRow
        activeRow = row
        wantedRow = row
        focusOwed = true
        rows[row].moveTo(card, scope, density, ::showFocus)
        if (elsewhere) vertical.go(row, scope) {
            val before = pageScroll(list.firstVisibleItemIndex, heights())
            list.scrollTo(between(vertical.value, rows.size) { pageScroll(it, heights()) }, before)
            showFocus()
        }
    }

    /** Tells the cards how they look, now that the focus has moved; a page that composes does not wait for the next step. */
    private fun showFocus() = Snapshot.withoutReadObservation {
        rows.forEachIndexed { index, row -> row.showFocus(share(index)) }
    }

    /** How much of the focus the row at [row] has. */
    private fun share(row: Int): Float = vertical.nearness(row) * attention.nearness(1)

    private fun heights(): List<Float> = rows.map { it.height }

    /**
     * How much of the focus the card at [row], [card] shows, from 0 to 1. Layers read this and [asideOf] as they are,
     * never through a `derivedStateOf`: working one out there tells every waiting layer to change, and Compose UI (1.13)
     * fills them all through one shared scope, so the layer being filled would keep the look of the last one told.
     */
    internal fun focusOf(row: Int, card: Int): Float = look(row, card)?.focus ?: 0f

    /** How much of a focused card's growth the card at [row], [card] has moved aside for, from 0 to 1. */
    internal fun asideOf(row: Int, card: Int): Float = look(row, card)?.aside ?: 0f

    private fun look(row: Int, card: Int): CardLook? = rows.getOrNull(row)?.look(card) { share(row) }
}

/**
 * How a card looks while the focus moves. Each has its own, written at every step but heard only when it changes: read
 * from the moving focus itself, a step would draw every card of the page again.
 */
@Stable
internal class CardLook {
    var focus by mutableFloatStateOf(0f)
        private set
    var aside by mutableFloatStateOf(0f)
        private set

    /** For the item [card] of a row that has [share] of the focus, which stands at [cursor]. */
    fun show(card: Int, cursor: Cursor, share: Float) {
        focus = share * cursor.nearness(card)
        aside = share * (card - cursor.value).coerceIn(0f, 1f)
    }
}

/** A row of the page: the card you are on in it, and how far it is scrolled. */
@Stable
internal class RowState(active: Int, row: VideoRow, density: Density, private val start: Dp) {
    var count = row.videos.size
    var active by mutableIntStateOf(active.coerceIn(0, (count - 1).coerceAtLeast(0)))
        private set
    val cursor = Cursor(this.active)

    /** Whether there is room for the wave under a picture, decided by the videos the row starts with. */
    val hasWave = row.videos.any { it.watched != null }
    val height = density.rowHeight(hasWave)
    val list: LazyListState = with(density) {
        val scroll = rowScroll(this@RowState.active, count, start)
        LazyListState((scroll / cardStep()).toInt(), (scroll % cardStep()).roundToInt())
    }
    private val requesters = mutableMapOf<Int, FocusRequester>()
    private val looks = mutableMapOf<Int, CardLook>()

    fun requester(card: Int): FocusRequester = requesters.getOrPut(card) { FocusRequester() }

    /** The look of [card], which the first to ask for it makes; [share] is how much of the focus this row has. */
    fun look(card: Int, share: () -> Float): CardLook = looks.getOrPut(card) {
        Snapshot.withoutReadObservation { CardLook().apply { show(card, cursor, share()) } }
    }

    fun showFocus(share: Float) = looks.forEach { (card, look) -> look.show(card, cursor, share) }

    /** Moves the focus to [card]; [onMove] runs at each step, once the row is scrolled. */
    fun moveTo(card: Int, scope: CoroutineScope, density: Density, onMove: () -> Unit) {
        if (card == active) return
        active = card
        cursor.go(card, scope) {
            with(density) {
                val before = list.firstVisibleItemIndex * cardStep()
                list.scrollTo(between(cursor.value, count) { rowScroll(it, count, start) }, before)
            }
            onMove()
        }
    }
}

/** Scrolls to [target] px from the start, now; [before] is where the first item on screen begins. */
private fun LazyListState.scrollTo(target: Float, before: Float) {
    val now = before + firstVisibleItemScrollOffset
    dispatchRawDelta((target - now).roundToInt().toFloat()) // Whole px: the list keeps the fractions it cannot scroll.
}
