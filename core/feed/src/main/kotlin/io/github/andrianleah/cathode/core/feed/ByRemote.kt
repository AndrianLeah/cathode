package io.github.andrianleah.cathode.core.feed

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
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
import androidx.compose.ui.layout.Remeasurement
import androidx.compose.ui.layout.RemeasurementModifier
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.SemanticsModifierNode
import androidx.compose.ui.node.invalidateSemantics
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import io.github.andrianleah.cathode.core.designsystem.component.KeyPace
import io.github.andrianleah.cathode.core.designsystem.component.isRepeated
import io.github.andrianleah.cathode.core.designsystem.component.rememberScreenReader
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

// What rows and grids of videos share: the remote moves the focus in them, and only it.

/**
 * What a list makes ready past the screen's edges while nothing moves, and keeps there: a screen of rows either way. A row
 * takes longer to make than a frame lasts: made as it comes on screen, it would hold the page still. As much is kept
 * behind as ahead: a step ends by springing back a little, which for the list is going the other way, and with less
 * behind it would drop the row it had just made below, to make it again within a frame of the next step.
 */
internal val ROWS_READY = LazyLayoutCacheWindow(aheadFraction = 1f, behindFraction = 1f, isNonScrollCachingEnabled = true)

/** After this long without a move, in ms, a held key runs no more. */
private const val STOPPED_MS = 250L

/**
 * A key held down where there is much to make for each step. It goes some ten steps a second; and until it stops, what it
 * [runs] past is not dressed up for the focus, nor given it.
 */
@Stable
internal class HeldKey(private val scope: CoroutineScope) {
    val pace = KeyPace()
    var runs by mutableStateOf(false)
        private set

    private var stopping: Job? = null

    /** Something moved, by a key that is [held] or not. */
    fun moved(held: Boolean) {
        stopping?.cancel()
        runs = held
        // It also stops by itself, as at the last step, or when something else gets to hear that the key is up.
        if (held) stopping = scope.launch {
            delay(STOPPED_MS)
            runs = false
        }
    }

    /** Hears of each [event], for the one that says that the key is up. */
    fun hear(event: KeyEvent) {
        if (event.type == KeyEventType.KeyUp) moved(held = false)
    }
}

/**
 * Whether a service that reads the screen [hears] of what stands here. It is told of all that comes and goes, and at each
 * change Compose goes through the page for it: with a service on, that takes as long as the drawing. So it does not hear
 * of what is ready but does not show, nor of what a held key runs through, until that stops. As that changes nothing is
 * made again.
 */
internal fun Modifier.readAloud(hears: () -> Boolean): Modifier = this then ReadAloud(hears)

/**
 * [readAloud] for a page of lists, which one goes through by [key]. While something on it [moves] only a screen reader
 * hears it: for any other service Compose would go through all of it in each frame that scrolls, and between them.
 */
@Composable
internal fun Modifier.readAloudAtRest(key: HeldKey, moves: () -> Boolean): Modifier {
    val screenReader = rememberScreenReader()
    return readAloud { !key.runs && (screenReader.value || !moves()) }
}

private data class ReadAloud(val hears: () -> Boolean) : ModifierNodeElement<ReadAloudNode>() {
    override fun create() = ReadAloudNode(hears)

    override fun update(node: ReadAloudNode) {
        node.hears = hears
        node.invalidateSemantics()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "readAloud"
    }
}

private class ReadAloudNode(var hears: () -> Boolean) : Modifier.Node(), SemanticsModifierNode {
    override val shouldClearDescendantSemantics: Boolean get() = !hears()

    override fun SemanticsPropertyReceiver.applySemantics() = Unit
}

/**
 * What a list shows as it first comes: the item at [first], and with each frame [atOnce] more either way until the
 * [onScreen] nearest have come. Made all at once, those that fill the screen would hold the page still. Those further away
 * are made ahead, when there is time, and never wait. Lists that stand on a page together share [oneByOne], so that they
 * take turns too.
 *
 * What a list makes ready past the screen's edge may itself be such a list. There Compose lays out nothing that comes
 * later, until it shows, and then all of it within one frame. As a modifier around the list, this has each laid out with
 * the frame after it came.
 */
@Stable
internal class Turns(
    private val first: Int,
    private val atOnce: Int,
    private val onScreen: Int,
    private val oneByOne: Mutex,
) : RemeasurementModifier {
    private var come by mutableIntStateOf(atOnce)
    private var around: Remeasurement? = null

    override fun onRemeasurementAvailable(remeasurement: Remeasurement) {
        around = remeasurement
    }

    fun hasCome(item: Int): Boolean = abs(item - first) !in come until onScreen

    suspend fun run() {
        while (come < onScreen) {
            oneByOne.withLock { withFrameNanos { come += atOnce } }
            withFrameNanos { around?.forceRemeasure() }
        }
    }
}

@Composable
internal fun rememberTurns(first: Int, atOnce: Int, onScreen: Int, oneByOne: Mutex? = null): Turns {
    val turns = remember { Turns(first, atOnce, onScreen, oneByOne ?: Mutex()) }
    LaunchedEffect(turns) { turns.run() }
    return turns
}

/** Shows [content] once the turn of [item] has come, and until then the [room] it will take. */
@Composable
internal fun Turns.Item(item: Int, room: Modifier, content: @Composable () -> Unit) {
    val hasCome by remember(this, item) { derivedStateOf { hasCome(item) } }
    if (hasCome) content() else Spacer(room)
}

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

/** A card among others: it takes the focus once it is [awaited] there. */
@Composable
internal fun Modifier.cardFocus(requester: FocusRequester, awaited: Boolean, onFocused: () -> Unit): Modifier =
    focusOnce(awaited, requester, onFocused).arrowsLeadNowhere()

/** The remote's arrows never move the focus on from here by themselves: what is around says where they go. */
fun Modifier.arrowsLeadNowhere(): Modifier = focusProperties {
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
