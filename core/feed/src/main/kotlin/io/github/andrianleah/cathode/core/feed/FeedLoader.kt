package io.github.andrianleah.cathode.core.feed

import android.os.SystemClock
import android.util.Log
import io.github.andrianleah.cathode.core.model.Card
import io.github.andrianleah.cathode.core.model.CardRow
import io.github.andrianleah.cathode.core.model.Connection
import io.github.andrianleah.cathode.core.model.cameBack
import io.github.andrianleah.cathode.core.model.plus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** What a page of cards has to show. */
sealed interface FeedState<out T : Card> {
    data object Loading : FeedState<Nothing>
    data class Rows<T : Card>(val rows: List<CardRow<T>>) : FeedState<T>

    /** It was read, and has not a single card. */
    data object Empty : FeedState<Nothing>
    data object Offline : FeedState<Nothing>
    data object Error : FeedState<Nothing>
}

/**
 * Loads a page of rows from [source] and keeps it for as long as [scope] lasts: each part as it comes, more of a row
 * when asked, and the whole page again when the connection is back or the page is out of date (see [Loads]).
 * Everything here runs on the scope's one thread.
 */
class FeedLoader<T : Card>(
    private val source: () -> Flow<List<CardRow<T>>>,
    private val connection: Connection,
    scope: CoroutineScope,
    now: () -> Long = SystemClock::elapsedRealtime,
) {
    private val shown = MutableStateFlow<FeedState<T>>(FeedState.Loading)
    val state: StateFlow<FeedState<T>> = shown.asStateFlow()

    private lateinit var load: Load
    private val loads = Loads(scope, now) { own ->
        shown.value = FeedState.Loading
        load = Load(own).also { it.start() }
    }

    init {
        loads.start()
    }

    /** Starts the page again from nothing; what an older load still brings is dropped. */
    fun reload() = loads.start()

    /** The page starts again when it next shows. */
    fun expire() = loads.expire()

    /**
     * The page is on screen again: one that is out of date starts again, and so does an empty one, since of some lists the
     * engine does not tell one that could not be read from one without videos.
     */
    fun onShown() = if (shown.value == FeedState.Empty) reload() else loads.onShown()

    /** Adds the next cards to the row at [row], unless it has no more or they are already on their way. */
    fun loadMore(row: Int) = load.more(row)

    /** One load of the page, with all it asks for: they end together. */
    private inner class Load(private val own: CoroutineScope) {
        private val rows = mutableListOf<CardRow<T>>()
        private val growing = mutableSetOf<Int>()

        fun start() {
            own.launch { page() }
        }

        private suspend fun page() {
            var failed = false
            source().catch {
                Log.w(TAG, "The page could not be read", it)
                failed = true
            }.collect { part ->
                // Rows are only ever added, and those already here may have grown since.
                rows += part.drop(rows.size)
                show()
            }
            if (rows.isNotEmpty()) return
            when {
                connection.cameBack(gone = { shown.value = FeedState.Offline }) -> reload()
                failed -> shown.value = FeedState.Error
                else -> shown.value = FeedState.Empty
            }
        }

        fun more(row: Int) {
            if (rows.getOrNull(row)?.next == null || !growing.add(row)) return
            own.launch {
                rows[row] = rows[row].longer(online = { connection.online.first() })
                growing -= row
                show()
            }
        }

        private fun show() {
            if (rows.isNotEmpty()) shown.value = FeedState.Rows(rows.toList())
        }
    }

    private companion object {
        const val TAG = "CathodeFeed"
    }
}
