package io.github.andrianleah.cathode.core.engine

import android.util.Log
import com.liskovsoft.mediaserviceinterfaces.data.ChatItem
import io.github.andrianleah.cathode.core.model.ChatMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.IOException

/** More than the chat ever shows: about what the service sends at first, three times. */
private const val WAITING = 200

/** The ids that are remembered; one that comes again does so soon. */
private const val REMEMBERED = 1_000

/** The ends of a website's name, with the letters and dots that pass for them, and nothing after. */
private val WEBSITE = Regex("""[.\u2804]\s*(?:[c\u0441][o\u043E][m\u043C]|[x\u0445][y\u0443]z)(?!\p{L})""", RegexOption.IGNORE_CASE)

/** After no answer, or one that does not say how to go on, it is asked for from the start again, this much later. */
private const val AGAIN_MS = 5_000L

/** What was written since the last time; [next] asks for what comes after it, not sooner than in [waitMs]. */
internal class ChatLot(val items: List<ChatItem>, val next: String?, val waitMs: Int?)

/** One question to the service. */
internal interface ChatRequest {
    /** Holds its thread until the answer is there, and throws when none comes. */
    @Throws(IOException::class)
    fun answer(): ChatLot

    /** Lets it go, whatever it waits for; from any thread. */
    fun cancel()
}

internal fun interface ChatDoor {
    fun request(key: String): ChatRequest
}

/** What people write while a stream is live, from the engine. None of it is ever logged, nor who wrote it. */
internal class EngineChat(private val door: ChatDoor, private val io: CoroutineDispatcher = Dispatchers.IO) {
    /**
     * What is written from now on, and a little of before; the service is asked only while this is collected. When the
     * messages come faster than they are read, the oldest go.
     */
    fun of(key: String): Flow<ChatMessage> = flow {
        val seen = LinkedHashSet<String>()
        var next = key
        while (true) {
            val lot = ask(next)
            lot?.messages?.forEach { if (seen.remember(it.id)) emit(it) }
            next = lot?.next ?: key
            delay(lot?.takeIf { it.next != null }?.waitMs?.toLong() ?: AGAIN_MS)
        }
    }.buffer(WAITING, BufferOverflow.DROP_OLDEST).flowOn(io)

    private class Lot(val messages: List<ChatMessage>, val next: String?, val waitMs: Int?)

    /** Null when the service does not answer. */
    private suspend fun ask(key: String): Lot? = try {
        val lot = door.request(key).await()
        Lot(lot.items.mapNotNull { it.toMessage() }, lot.next.unlessBlank(), lot.waitMs)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("CathodeChat", "The live chat does not answer: ${e.javaClass.simpleName}")
        null
    }

    private suspend fun ChatRequest.await(): ChatLot = suspendCancellableCoroutine { waiting ->
        waiting.invokeOnCancellation { cancel() }
        waiting.resumeWith(runCatching { answer() })
    }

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
