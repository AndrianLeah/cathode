package io.github.andrianleah.cathode.core.feed

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.Dp
import io.github.andrianleah.cathode.core.designsystem.token.Space

/**
 * What a page has over its first row, and goes away with it: [height] tall, with what it leaves free under itself. If it
 * [takesFocus], one thing in [content] does, with the modifier it is given: Up goes there from the first row, and Down
 * back. It comes with the rows, unless a [FeedPage] is to have it [always]: then also before them, and when there are none.
 */
@Immutable
class Above(
    val height: Dp,
    val takesFocus: Boolean = true,
    val always: Boolean = false,
    val content: @Composable (focus: Modifier) -> Unit,
)

/** Takes the focus when the rows of [state] give it to what stands over them. */
@Composable
internal fun Modifier.aboveFocus(state: RowsState): Modifier =
    focusOnce(state.focusOwed && state.isAbove, state.aboveRequester, state::onAboveFocused)

/** [above] for as long as its page shows, over the rows of [state] as they scroll; [onDown] says where Down goes from it. */
@Composable
internal fun BoxScope.Header(above: Above, state: RowsState, onDown: () -> Unit) {
    val shows by remember(state) { derivedStateOf { state.activeRow == 0 } }
    Box(
        Modifier
            .graphicsLayer { translationY = -state.scrolledAway() }
            .padding(top = Space.pageTop)
            .height(above.height)
            .readAloud(shows)
            .onFocusChanged { state.headerHasFocus = it.hasFocus }
            .arrowsStay()
            .onKeyEvent { event -> event.isDown(Key.DirectionDown).also { if (it) onDown() } },
    ) { above.content(Modifier.aboveFocus(state)) }
}

internal fun KeyEvent.isDown(key: Key): Boolean = type == KeyEventType.KeyDown && this.key == key
