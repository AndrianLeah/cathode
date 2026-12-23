package io.github.andrianleah.cathode.core.engine

import android.util.Log
import com.liskovsoft.mediaserviceinterfaces.LiveChatService
import com.liskovsoft.mediaserviceinterfaces.data.ChatItem
import io.github.andrianleah.cathode.core.model.ChatMessage
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.rx2.asFlow

/** More than the chat ever shows: about what the service sends at first, three times. */
private const val WAITING = 200

/** The ids that are remembered; one that comes again does so soon. */
private const val REMEMBERED = 1_000

/** The ends of a website's name, with the letters and dots that pass for them, and nothing after. */
private val WEBSITE = Regex("""[.\u2804]\s*(?:[c\u0441][o\u043E][m\u043C]|[x\u0445][y\u0443]z)(?!\p{L})""", RegexOption.IGNORE_CASE)

/** What people write while a stream is live, from the engine. None of it is ever logged, nor who wrote it. */
internal class EngineChat(
    private val service: () -> LiveChatService,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    /**
     * What is written from now on, and a little of before; the engine listens only while this is collected. It speaks on
     * the main thread and must not be held there: when the messages come faster than they are read, the oldest go.
     */
    fun of(key: String): Flow<ChatMessage> = flow {
        val seen = LinkedHashSet<String>()
        service().openLiveChatObserve(key).asFlow().buffer(WAITING, BufferOverflow.DROP_OLDEST).collect { item ->
            item.toMessage()?.takeIf { seen.remember(it.id) }?.let { emit(it) }
        }
    }.flowOn(io).catch { Log.w("CathodeChat", "The live chat ended: ${it.javaClass.simpleName}") }

    /** False when it is there already. */
    private fun LinkedHashSet<String>.remember(id: String): Boolean =
        add(id).also { if (size > REMEMBERED) remove(first()) }

    /** Null when it says nothing (the service sends its own custom pictures as no text), or somebody named after a website does. */
    private fun ChatItem.toMessage(): ChatMessage? {
        val author = authorName.unlessBlank().orEmpty()
        if (WEBSITE.containsMatchIn(author)) return null
        return ChatMessage(id.unlessBlank() ?: return null, author, authorPhoto.unlessBlank(), message.unlessBlank() ?: return null)
    }
}
