package io.github.andrianleah.cathode.feature.player

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.Constraints
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.andrianleah.cathode.core.designsystem.component.Avatar
import io.github.andrianleah.cathode.core.designsystem.component.fadingAtEnds
import io.github.andrianleah.cathode.core.designsystem.component.saysAll
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.Springs
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.model.ChatMessage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.roundToInt

/** Under the newest message, where the next one comes in. */
private val UNDER = Space.step16

/** What people write while the stream is live. There is nothing to press: it goes on by itself, and the engine listens only while it is open. */
@Composable
internal fun ChatPane(chat: Flow<ChatMessage>, entry: FocusRequester) =
    Pane(stringResource(R.string.player_chat), Modifier.testTag("chat pane")) {
        val state = rememberChat(chat)
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        LaunchedEffect(state, lifecycle) { lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { state.follow() } }
        when {
            state.messages.isNotEmpty() -> Messages(state, Modifier.focusRequester(entry))
            state.isQuiet -> Says(stringResource(R.string.player_chat_quiet), entry = entry)
            else -> PaneLoading(entry)
        }
    }

/**
 * The newest at the bottom. One that comes in has the others placed anew, and one layer moves them all to where they are then.
 * The first ones, there all at once, are made one with each frame, from the newest up: together they would hold a frame, and
 * so the video, which may still be on its way to the side.
 */
@Composable
private fun Messages(state: ChatState, modifier: Modifier) {
    val rise = remember { Animatable(state.written) }
    LaunchedEffect(state) { snapshotFlow { state.written }.collectLatest { rise.animateTo(it, Springs.defaultSpatial(), rise.velocity) } }
    var made by remember { mutableIntStateOf(1) }
    LaunchedEffect(state) {
        while (made < state.messages.size) withFrameNanos { made++ }
        made = Int.MAX_VALUE
    }
    val messages = state.messages.takeLast(made)
    val under = with(LocalDensity.current) { UNDER.toPx() }
    val gap = with(LocalDensity.current) { Space.step6.toPx() }
    val all = state.messages.sumOf { it.height + gap.toDouble() }.toFloat() - gap
    val room = remember { floatArrayOf(0f) } // As drawn last: the drawing alone reads it.
    val last = messages.last().message
    Box(
        modifier
            .fillMaxSize()
            .testTag("messages")
            .focusable()
            .semantics { liveRegion = LiveRegionMode.Polite }
            .saysAll(listOf(last.author, last.text).filter(String::isNotEmpty).joinToString(", "))
            .clipToBounds()
            .fadingAtEnds(before = { all + under - room[0] }, after = { under }),
    ) {
        Layout(
            content = { for (message in messages) key(message.message.id) { Message(message) } },
            modifier = Modifier.graphicsLayer { translationY = state.written - rise.value },
        ) { measurables, constraints ->
            val rows = measurables.map { it.measure(Constraints()) }
            room[0] = constraints.maxHeight.toFloat()
            layout(constraints.maxWidth, constraints.maxHeight) {
                var bottom = constraints.maxHeight - under
                for (index in rows.indices.reversed()) {
                    if (bottom < -messages[index].height) break // Out of sight for good.
                    rows[index].place(0, (bottom - messages[index].height).roundToInt())
                    bottom -= messages[index].height + gap
                }
            }
        }
    }
}

@Composable
private fun Message(laid: LaidMessage) {
    val message = laid.message
    val height = with(LocalDensity.current) { laid.height.toDp() }
    Box(
        Modifier.size(Size.pane, height).clearAndSetSemantics { testTag = "message" }.drawBehind {
            val start = CHAT_TEXT.toPx()
            laid.name?.let { drawText(it, SysColor.onSurfaceVariant, Offset(start, 0f)) }
            drawText(laid.text, SysColor.onSurface, Offset(start, (laid.name?.size?.height ?: 0).toFloat()))
        },
    ) { Avatar(message.author, message.pictureUrl, Size.avatarMessage) }
}
