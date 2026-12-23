package io.github.andrianleah.cathode.core.engine

import android.util.Log
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager
import io.github.andrianleah.cathode.core.model.Card
import io.github.andrianleah.cathode.core.model.CardRow
import io.github.andrianleah.cathode.core.model.Search
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import java.io.IOException

/** What Cathode asks of the engine's search, whose classes only Java can name (see [EngineSearchDoor]). */
internal interface SearchDoor {
    /** What is found, asked with the account in use or as anybody; null when the service did not answer. */
    fun results(words: String, asYou: Boolean): List<MediaGroup>?

    /** What comes after [group], one of [results], asked in the same way. */
    fun more(group: MediaGroup, asYou: Boolean): MediaGroup?

    /** Asked as anybody; null when there are none. */
    fun suggestions(words: String): List<String>?

    fun past(): List<String>
    fun keep(words: String)
    fun forget(words: String)
}

/** The engine's search, with Shorts left out. What is searched for goes in no log, and in no error, which others log. */
class EngineSearch internal constructor(private val asking: Asking, private val door: SearchDoor) : Search {
    constructor(accounts: EngineAccounts) : this(Asking({ YouTubeServiceManager.instance().contentService }, accounts.session), EngineSearchDoor())

    override suspend fun suggestions(words: String): List<String> = sendable(words)?.let { sent ->
        asking.asAnybody { flow { emit(door.suggestions(sent).orEmpty()) } }.unsaid().first()
    }.orEmpty()

    override fun results(words: String, quiet: Boolean): Flow<List<CardRow<Card>>> {
        val sent = sendable(words) ?: return flowOf(emptyList())
        val rows = Rows({ door.more(it, asYou = !quiet) }, MediaItem::toCard)
        val answer = flow {
            if (!quiet) door.keep(sent)
            emit(door.results(sent, asYou = !quiet) ?: throw IOException("No answer"))
        }.asPage { groups -> groups.mapIndexedNotNull { at, group -> if (at == 0) rows.first(group) else rows.row(group) } }
        return (if (quiet) asking.asAnybody { answer } else asking.asYou { answer }).unsaid()
    }

    /** The first row holds what was searched for: it is read on past the Shorts it may begin with, and has no title. */
    private fun Rows<Card>.first(group: MediaGroup) = row(group, MOST_PAGES)?.copy(title = "")

    override suspend fun past(): List<String> = asking.asAnybody { flow { emit(door.past()) } }.first()

    override suspend fun keep(words: String) = sendable(words)?.let { of(door::keep, it) } ?: Unit

    override suspend fun forget(words: String) = of(door::forget, words)

    private suspend fun of(change: (String) -> Unit, words: String) = asking.asAnybody { flow { emit(change(words)) } }.first()

    /** An error's text, and those under it, may have the words in it. */
    private fun <T> Flow<T>.unsaid(): Flow<T> = catch { error ->
        Log.w("CathodeSearch", "A search failed: " + generateSequence(error) { it.cause }.take(4).joinToString(" < ") { it.javaClass.simpleName })
        throw IOException("A search failed")
    }

    private companion object {
        /** As many of the first row's, when they hold Shorts alone: that is a page or two for some words. */
        const val MOST_PAGES = 3
    }
}

/**
 * [words] as they can be sent, or null when nothing is left to search for. The engine puts them into its request as they
 * are, where a backslash or a line break is another sign.
 */
private fun sendable(words: String): String? =
    words.map { if (it == '\\' || it.isISOControl()) ' ' else it }.joinToString("").trim().replace(SPACES, " ").ifEmpty { null }

private val SPACES = Regex(" +")
