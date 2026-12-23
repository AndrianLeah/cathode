package io.github.andrianleah.cathode.feature.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.Type
import io.github.andrianleah.cathode.core.model.ChatMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.CoroutineContext

/** So many show at once as the chat opens: about as many as there is room for. */
private const val AT_FIRST = 10

/** The service sends what was written in lots, every few seconds: after the first message the rest of its lot is there within this. */
private const val LOT_MS = 100L

/** Then they come in one by one, this far apart. */
private const val APART_MS = 250L

/** So many can wait for that; when more do, the oldest never show. */
private const val WAITING = 8

/** Those that no longer show go, too. */
private const val KEPT = 50

/** For this long somebody may still write something before it says that nobody has. */
private const val QUIET_MS = 8_000L

/** What is written while a stream is live, a few of the latest, in the order and at the pace they show. */
@Stable
internal class ChatState(
    private val chat: Flow<ChatMessage>, private val setter: ChatSetter, private val background: CoroutineContext = Dispatchers.Default,
) {
    private val shown = mutableStateListOf<LaidMessage>()
    val messages: List<LaidMessage> get() = shown

    /** How tall all that has shown would be: a new message adds its own height. */
    var written by mutableStateOf(0f)
        private set

    /** Nobody has written anything yet. */
    var isQuiet by mutableStateOf(false)
        private set

    /** Listens for as long as it runs; again, it starts from the latest. */
    suspend fun follow(): Unit = coroutineScope {
        shown.clear()
        isQuiet = false
        val waiting = ArrayDeque<ChatMessage>()
        var room = AT_FIRST
        val news = Channel<Unit>(Channel.CONFLATED)
        launch {
            chat.collect {
                waiting += it
                while (waiting.size > room) waiting.removeFirst()
                news.trySend(Unit)
            }
        }
        val quiet = launch {
            delay(QUIET_MS)
            isQuiet = true
        }
        news.receive()
        quiet.cancel()
        delay(LOT_MS)
        val first = waiting.toList()
        waiting.clear()
        room = WAITING
        show(first)
        while (true) {
            val next = waiting.removeFirstOrNull()
            if (next == null) {
                news.receive()
            } else {
                show(listOf(next))
                delay(APART_MS)
            }
        }
    }

    private suspend fun show(new: List<ChatMessage>) {
        val laid = withContext(background) { new.map(setter::set) }
        Snapshot.withMutableSnapshot {
            shown += laid.filter { one -> shown.none { it.message.id == one.message.id } }.onEach { written += it.height + setter.gap }
            while (shown.size > KEPT) shown.removeAt(0)
            isQuiet = false
        }
    }
}

/** A message laid out, once: its parts, and how tall it is with them, in px. */
internal class LaidMessage(val message: ChatMessage, val name: TextLayoutResult?, val text: TextLayoutResult, val height: Float)

/** Lays messages out, away from the main thread. */
internal class ChatSetter(private val measurer: TextMeasurer, density: Density) : Density by density {
    val gap = Space.step6.toPx()
    private val width = Constraints.fixedWidth((Size.pane - CHAT_TEXT).roundToPx())

    fun set(message: ChatMessage): LaidMessage {
        val name = message.author.ifEmpty { null }?.let {
            measurer.measure(it, Type.bodySmall, TextOverflow.Ellipsis, softWrap = false, maxLines = 1, constraints = Constraints(maxWidth = width.maxWidth))
        }
        val text = measurer.measure(message.text, Type.bodyMedium.copy(textDirection = TextDirection.Content), constraints = width)
        return LaidMessage(message, name, text, maxOf((name?.size?.height ?: 0) + text.size.height.toFloat(), Size.avatarMessage.toPx()))
    }
}

/** Where a message's text starts: beside whose it is. */
internal val CHAT_TEXT = Size.avatarMessage + Space.step4

@Composable
internal fun rememberChat(chat: Flow<ChatMessage>): ChatState {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val density = LocalDensity.current
    return remember(chat, measurer, density) { ChatState(chat, ChatSetter(measurer, density)) }
}
