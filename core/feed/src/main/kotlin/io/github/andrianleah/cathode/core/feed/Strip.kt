package io.github.andrianleah.cathode.core.feed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.util.lerp
import io.github.andrianleah.cathode.core.designsystem.token.Space
import kotlinx.coroutines.CoroutineScope
import kotlin.math.roundToInt

/** Two cards on each side are ready before they come on screen, and stay: see [ROWS_READY]. */
private fun ready(sizes: StripSizes) =
    ((sizes.card + sizes.gap) * 2).let { LazyLayoutCacheWindow(it, it, isNonScrollCachingEnabled = true) }

private val NothingReady = LazyLayoutCacheWindow(Dp.Hairline, Dp.Hairline)

/**
 * A row of [count] cards that nothing takes the focus in: the [active] one is larger, and stands in the second place as
 * long as the row does not end. Each [card] is told how much of the active one it is, from 0 to 1, to read as it draws.
 */
@Composable
fun CardStrip(
    count: Int,
    active: Int,
    sizes: StripSizes,
    height: Dp,
    modifier: Modifier = Modifier,
    card: @Composable (index: Int, current: () -> Float, modifier: Modifier) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val strip = remember(count, sizes, density) { Strip(active, count, sizes, density) }
    LaunchedEffect(strip, active) { strip.moveTo(active, scope) { strip.showFocus(1f) } }
    StripRow(strip, count, height, modifier) { index ->
        val look = remember(strip, index) { strip.look(index) { 1f } }
        card(index, { look.focus }, Modifier.graphicsLayer { translationX = look.aside })
    }
}

/**
 * The [count] cards of [strip], where it says. The row begins where the active card's tone does: what has gone by is cut
 * there. Until it is to be [ready], only what shows is made.
 */
@Composable
internal fun StripRow(
    strip: Strip,
    count: Int,
    height: Dp,
    modifier: Modifier = Modifier,
    ready: () -> Boolean = { true },
    card: @Composable (index: Int) -> Unit,
) = LazyRow(
    state = strip.list,
    modifier = modifier
        .padding(start = strip.sizes.start - Space.focusInset)
        .fillMaxWidth()
        .height(height),
    contentPadding = PaddingValues(start = Space.focusInset, end = strip.sizes.end),
    horizontalArrangement = Arrangement.spacedBy(strip.sizes.gap),
    userScrollEnabled = false,
    cacheWindow = ready().let { now -> remember(strip.sizes, now) { if (now) ready(strip.sizes) else NothingReady } },
) {
    items(count) { card(it) }
}

/**
 * How a card looks while the focus moves. Each has its own, written at every step but heard only when it changes: read
 * from the moving focus itself, a step would draw every card of the page again.
 */
@Stable
internal open class CardLook {
    /** How much of the focus it shows, from 0 to 1. */
    var focus by mutableFloatStateOf(0f)

    /** How much of its width it gives to the one with the focus, from 0 to 1. */
    var squeeze by mutableFloatStateOf(0f)

    /** How far it has moved aside, in px. */
    var aside by mutableFloatStateOf(0f)
}

/**
 * How many cards a row has and, should some have come since, how it stood [before]: it goes on standing so, and gives that
 * up only as the focus moves on, since where each card stands near the row's end is another in a longer row.
 */
private class Cards(val count: Int, private var before: Cards? = null) {
    /** How much is left of how it stood before. */
    private val left = Cursor(if (before == null) 0 else 1)

    /** Whether it has begun to give that up, which nothing shows before the next frame. */
    private var settles = false

    fun grown(count: Int) = Cards(count, before = before?.takeUnless { settles } ?: this)

    /** Goes over to how a row of [count] cards stands; [onMove] runs at each step. */
    fun settle(scope: CoroutineScope, onMove: () -> Unit) {
        if (before == null) return
        settles = true
        left.go(0, scope) {
            if (left.value == 0f) before = null
            onMove()
        }
    }

    /** What is worked out from the row's count, as the row stands now. */
    fun of(value: (count: Int) -> Float): Float {
        val now = value(count)
        val then = before?.of(value) ?: return now
        return lerp(now, then, left.value)
    }
}

/** A row of cards: the one you are on in it, how far it is scrolled, and how each of them looks. */
@Stable
internal open class Strip(active: Int, count: Int, val sizes: StripSizes, val density: Density) {
    private var cards = Cards(count)
    val count: Int get() = cards.count
    var active by mutableIntStateOf(active.coerceIn(0, (count - 1).coerceAtLeast(0)))
        private set
    val cursor = Cursor(this.active)
    val list: LazyListState = with(density) {
        val scroll = rowScroll(this@Strip.active, count, sizes)
        LazyListState((scroll / cardStep(sizes)).toInt(), (scroll % cardStep(sizes)).roundToInt())
    }
    private val looks = mutableMapOf<Int, CardLook>()

    /** How much of the focus the row had as the looks were last told; not known at first. */
    private var told = Float.NaN

    /** The look of [card], which the first to ask for it makes; [share] is how much of the focus this row has. */
    fun look(card: Int, share: () -> Float): CardLook = looks.getOrPut(card) {
        Snapshot.withoutReadObservation {
            val now = share()
            if (now != 0f) told = now
            CardLook().apply { show(card, now) }
        }
    }

    /** Tells every card how it looks; those of a row without the focus once, since at rest they look alike wherever it was. */
    fun showFocus(share: Float) {
        if (share == 0f && told == 0f) return
        told = share
        looks.forEach { (card, look) -> look.show(card, share) }
    }

    private fun CardLook.show(card: Int, share: Float) = with(density) {
        val narrows = share > 0f && sizes.narrows
        val before = if (narrows) narrowBefore(card) else 0f
        focus = share * cursor.nearness(card)
        squeeze = if (narrows) share * (narrowBefore(card + 1) - before) else 0f
        aside = share * (sizes.growth.toPx() * (card - cursor.value).coerceIn(0f, 1f) - sizes.squeeze.toPx() * before)
    }

    /** How many cards before the one at [card] are narrower now, in part while the focus moves. */
    private fun narrowBefore(card: Int): Float = ofRow { focused, count -> narrowBefore(card, focused, count).toFloat() }

    /** What [value] gives for a row's count and the place of the focus, as the row stands now. */
    private inline fun ofRow(crossinline value: (focused: Int, count: Int) -> Float): Float =
        cards.of { count -> between(cursor.value, count) { value(it, count) } }

    /** More cards have come: there are [count] now. */
    fun grow(count: Int) {
        if (count != this.count) cards = cards.grown(count)
    }

    /** How far the row is scrolled now, in px. */
    fun scroll(): Float = ofRow { focused, count -> density.rowScroll(focused, count, sizes) }

    /** Moves the focus to [card]; [onMove] runs at each step, once the row is scrolled. */
    fun moveTo(card: Int, scope: CoroutineScope, onMove: () -> Unit) {
        if (card == active) return
        active = card
        val step = {
            list.scrollTo(scroll(), before = list.firstVisibleItemIndex * density.cardStep(sizes))
            onMove()
        }
        cursor.go(card, scope, step)
        cards.settle(scope, step)
    }
}

/** Scrolls to [target] px from the start, now; [before] is where the first item on screen begins. */
internal fun LazyListState.scrollTo(target: Float, before: Float) {
    val now = before + firstVisibleItemScrollOffset
    dispatchRawDelta((target - now).roundToInt().toFloat()) // Whole px: the list keeps the fractions it cannot scroll.
}
