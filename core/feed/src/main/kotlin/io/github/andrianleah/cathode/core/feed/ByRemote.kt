package io.github.andrianleah.cathode.core.feed

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import io.github.andrianleah.cathode.core.designsystem.component.isRepeated

// What rows and grids of videos share: the remote moves the focus in them, and only it.

/**
 * What a list makes ready past the screen's edges while nothing moves, and keeps there: a screen of rows below and less
 * above. A row takes longer to make than a frame lasts: made as it comes on screen, it would hold the page still.
 */
internal val ROWS_READY = LazyLayoutCacheWindow(aheadFraction = 1f, behindFraction = 0.66f, isNonScrollCachingEnabled = true)

/**
 * What a key does where the remote moves through cards: [move] goes by one place, down or to the right, and says whether
 * there was one. Left and Up do nothing at the first card and row: they are for what is around. Right and Down stay, and
 * [onEnd] hears of it once, however long the key is held.
 */
internal fun KeyEvent.moves(move: (down: Int, right: Int) -> Boolean, onEnd: (Key) -> Unit): Boolean {
    fun orEnd(moved: Boolean): Boolean {
        if (!moved && !isRepeated) onEnd(key)
        return true
    }
    if (type != KeyEventType.KeyDown) return false
    return when (key) {
        Key.DirectionLeft -> move(0, -1)
        Key.DirectionRight -> orEnd(move(0, 1))
        Key.DirectionUp -> move(-1, 0)
        Key.DirectionDown -> orEnd(move(1, 0))
        else -> false
    }
}

/** Takes the focus as soon as it is [awaited] and there to take it. */
@Composable
internal fun Modifier.focusOnce(awaited: Boolean, requester: FocusRequester, onFocused: () -> Unit): Modifier {
    if (awaited) LaunchedEffect(requester) { requester.requestFocus() }
    return focusRequester(requester).onFocusChanged { if (it.isFocused) onFocused() }
}

/** A card among others: it takes the focus once it is [awaited] there, and the remote's keys never move it on from here. */
@Composable
internal fun Modifier.cardFocus(requester: FocusRequester, awaited: Boolean, onFocused: () -> Unit): Modifier =
    focusOnce(awaited, requester, onFocused).focusProperties {
        left = FocusRequester.Cancel
        right = FocusRequester.Cancel
        up = FocusRequester.Cancel
        down = FocusRequester.Cancel
    }

/** A group that the arrows never lead out of by themselves: the page around it says where they go. */
internal fun Modifier.arrowsStay(): Modifier = focusProperties {
    onExit = { if (requestedFocusDirection in ARROWS) cancelFocusChange() }
}.focusGroup()

private val ARROWS = setOf(FocusDirection.Left, FocusDirection.Right, FocusDirection.Up, FocusDirection.Down)

/** The focus never scrolls a list by itself: the lists would aim again at a card that is still moving. */
internal object NeverByFocus : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = 0f
}
