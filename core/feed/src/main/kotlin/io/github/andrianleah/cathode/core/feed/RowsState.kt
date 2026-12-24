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
import io.github.andrianleah.cathode.core.designsystem.component.CardSize
import io.github.andrianleah.cathode.core.model.CardRow
import io.github.andrianleah.cathode.core.model.Video
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlin.math.roundToInt

/**
 * The state of a page of rows, kept while the page is away and when the app has to stop. For a page whose rows may give way
 * to others, [of] says which these are: with others it starts again from the first card.
 */
@Composable
fun rememberRowsState(of: Any? = null): RowsState {
    val scope = rememberCoroutineScope()
    return rememberSaveable(of, saver = listSaver(save = { it.save() }, restore = { RowsState(scope, it) })) {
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
    var activeRow by mutableIntStateOf((saved.firstOrNull() ?: 0).coerceAtLeast(0))
        private set

    /** Whether you are on what stands above the first row, and so on none of its cards. */
    internal var isAbove by mutableStateOf(saved.firstOrNull() == ABOVE)
        private set
    internal val aboveRequester = FocusRequester()

    /** What that takes over the first row, in px: nothing when it is not there; and whether something in it takes the focus. */
    private var aboveHeight by mutableFloatStateOf(0f)
    private var aboveTakesFocus = false

    /** Whether you are on the first card of the first row. */
    val atStart: Boolean get() = !isAbove && activeRow == 0 && activeCard(0) == 0

    /** The focus is to go to the active card, as soon as that is there to take it. */
    internal var focusOwed by mutableStateOf(false)
        private set

    internal val key = HeldKey(scope)

    /** Whether the page is on its way to where you are, or the row you are on. */
    internal val moves: Boolean get() = vertical.moves || attention.moves || rows.getOrNull(activeRow)?.cursor?.moves == true

    /** What the rows take turns by, for their cards to come: see [Turns]. */
    internal val oneByOne = Mutex()

    /** Whether Android's focus is in the rows. */
    internal var hasFocus = false

    /** The same of what stands above them, when it is there also without them (see [Header]). */
    internal var headerHasFocus = false

    private var savedCards by mutableStateOf(saved.drop(1))

    /** The row to come back to: the active one, unless it is still on its way. */
    private var wantedRow = activeRow
    private val rows = mutableStateListOf<RowState>() // Those who ask where you are hear when the rows come and go.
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
        if (isAbove) aboveRequester.requestFocus() else rows.getOrNull(activeRow)?.run { requester(active).requestFocus() }
    }

    /** Starts again from the first card: the rows that come next are others. */
    internal fun forget() {
        savedCards = emptyList()
        rows.clear()
        activeRow = 0
        wantedRow = 0
        isAbove = headerHasFocus
        focusOwed = false
    }

    internal fun save(): List<Int> = listOf(if (isAbove) ABOVE else wantedRow) + rows.map { it.active } + savedCards.drop(rows.size)

    internal fun row(row: Int): RowState = rows[row]

    /** From the top of the row at [row] to the next one's, in px. */
    internal fun height(row: Int): Float = rows[row].height + if (row == 0) aboveHeight else 0f

    internal fun isActive(row: Int, card: Int): Boolean = !isAbove && row == activeRow && card == rows.getOrNull(row)?.active

    /** Shows the focus, or lets it go: the card you are on stays the one you are on. */
    internal fun wake(awake: Boolean) {
        if (awake == this.awake) return
        this.awake = awake
        if (!awake) focusOwed = false
        attention.go(if (awake) 1 else 0, scope, ::showFocus)
    }

    /**
     * Takes note of what the page shows now, before it is laid out. Should there be less than before, or cards of another
     * [size], it starts again where you were. [start] and [resting] are those of [VideoRows], and here only for the first
     * time it shows.
     */
    internal fun fit(shown: List<CardRow<*>>, density: Density, size: CardSize, start: Dp, resting: Boolean, above: Above?) {
        aboveHeight = with(density) { above?.height?.roundToPx() ?: 0 }.toFloat()
        aboveTakesFocus = above?.takesFocus == true
        val leaves = isAbove && !aboveTakesFocus
        if (leaves) isAbove = false
        val less = rows.withIndex().any { (index, row) -> row.count > (shown.getOrNull(index)?.cards?.size ?: 0) }
        if (less || rows.any { it.size != size || it.density != density }) {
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
            if (known != null) known.grow(row.cards.size)
            // Which card it starts at is no reason to make the page again as that changes.
            else rows += Snapshot.withoutReadObservation { RowState(savedCards.getOrElse(index) { 0 }, row, density, size, start) }
        }
        val nearest = wantedRow.coerceIn(0, rows.lastIndex.coerceAtLeast(0))
        if (starts) list = LazyListState(firstVisibleItemIndex = nearest)
        else if (nearest != activeRow) list.requestScrollToItem(nearest)
        else if (!leaves) return
        activeRow = nearest
        vertical = Cursor(if (isAbove) ABOVE else nearest)
        showFocus()
        if ((hasFocus || leaves && headerHasFocus) && awake == true) focusOwed = true
    }

    /** Moves by one place, with a key that may be [held]; false when there is none that way. */
    internal fun move(rowsDown: Int = 0, cardsRight: Int = 0, held: Boolean = false): Boolean {
        if (isAbove) {
            if (rowsDown > 0) moveTo(activeRow, activeCard(activeRow))
            return rowsDown > 0
        }
        val row = activeRow + rowsDown
        if (row == ABOVE && aboveTakesFocus) {
            toAbove()
            return true
        }
        if (row !in rows.indices) return false
        val card = rows[row].active + cardsRight
        if (card !in 0 until rows[row].count) return false
        key.moved(held)
        moveTo(row, card)
        return true
    }

    /** Where Android's focus went: it is no longer owed, and if something else moved it the page follows. */
    internal fun onFocused(row: Int, card: Int) {
        if (isActive(row, card)) focusOwed = false else if (!focusOwed) moveTo(row, card)
    }

    /** The same, when it went to what stands above the first row. */
    internal fun onAboveFocused() {
        if (isAbove) focusOwed = false else if (!focusOwed) toAbove()
    }

    private fun moveTo(row: Int, card: Int) {
        if (row !in rows.indices) return
        val elsewhere = isAbove || row != activeRow
        isAbove = false
        activeRow = row
        wantedRow = row
        focusOwed = true
        rows[row].moveTo(card, scope, ::showFocus)
        if (elsewhere) goTo(row)
    }

    /** Goes to what stands above the first row, which stays where it is, and its card lets the focus go. */
    internal fun toAbove() {
        isAbove = true
        activeRow = 0
        wantedRow = 0
        focusOwed = true
        goTo(ABOVE)
    }

    private fun goTo(place: Int) {
        vertical.go(place, scope) {
            val before = pageScroll(list.firstVisibleItemIndex, heights())
            list.scrollTo(scroll(), before)
            showFocus()
        }
    }

    private fun scroll(): Float = between(vertical.value, rows.size) { pageScroll(it, heights()) }

    /** How far the first row has gone up from the top of the page, in px, and what stands over it with it: for a layer to read. */
    fun scrolledAway(): Float = scroll().roundToInt().toFloat() // As the list does it.

    /** How much of the rows' titles shows, from 0 while they rest to 1. */
    internal fun titles(): Float = attention.nearness(1)

    /** Tells the cards how they look, now that the focus has moved; a page that composes does not wait for the next step. */
    private fun showFocus() = Snapshot.withoutReadObservation {
        rows.forEachIndexed { index, row -> row.showFocus(share(index)) }
    }

    /** How much of the focus the row at [row] has. */
    private fun share(row: Int): Float = vertical.nearness(row) * titles()

    private fun heights(): List<Float> = rows.indices.map(::height)

    /**
     * How the card at [row], [card] looks, for as long as its row is there. Layers read it as it is, never through a
     * `derivedStateOf`: working one out there tells every waiting layer to change, and Compose UI (1.13) fills them all
     * through one shared scope, so the layer being filled would keep the look of the last one told.
     */
    internal fun look(row: Int, card: Int): CardLook = rows[row].look(card) { share(row) }

    private companion object {
        /** The place of what stands above the first row, among the rows. */
        const val ABOVE = -1
    }
}

/** A row of the page. */
@Stable
internal class RowState(active: Int, row: CardRow<*>, density: Density, val size: CardSize, start: Dp) :
    Strip(active, row.cards.size, videoSizes(size, start), density) {
    /** Whether there is room for the wave under a picture, decided by the videos the row starts with. */
    val hasWave = row.cards.any { (it as? Video)?.watched != null }
    val hasTitle = row.title.isNotBlank()
    val height = density.rowHeight(size, hasWave, hasTitle)
    private val requesters = mutableMapOf<Int, FocusRequester>()

    fun requester(card: Int): FocusRequester = requesters.getOrPut(card) { FocusRequester() }
}
