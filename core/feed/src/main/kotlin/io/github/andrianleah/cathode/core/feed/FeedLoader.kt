package io.github.andrianleah.cathode.core.feed

import android.os.SystemClock
import android.util.Log
import io.github.andrianleah.cathode.core.model.Connection
import io.github.andrianleah.cathode.core.model.VideoRow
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

/** What a page of videos has to show. */
sealed interface FeedState {
    data object Loading : FeedState
    data class Rows(val rows: List<VideoRow>) : FeedState

    /** It was read, and has not a single video. */
    data object Empty : FeedState
    data object Offline : FeedState
    data object Error : FeedState
}

/**
 * Loads a page of rows from [source] and keeps it for as long as [scope] lasts: each part as it comes, more videos of a
 * row when asked, and the whole page again when the connection is back or the page is out of date (see [Loads]).
 * Everything here runs on the scope's one thread.
 */
class FeedLoader(
    private val source: () -> Flow<List<VideoRow>>,
    private val connection: Connection,
    scope: CoroutineScope,
    now: () -> Long = SystemClock::elapsedRealtime,
) {
    private val shown = MutableStateFlow<FeedState>(FeedState.Loading)
    val state: StateFlow<FeedState> = shown.asStateFlow()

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

    /** Adds the next videos to the row at [row], unless it has no more or they are already on their way. */
    fun loadMore(row: Int) = load.more(row)

    /** One load of the page, with all it asks for: they end together. */
    private inner class Load(private val own: CoroutineScope) {
        private val rows = mutableListOf<VideoRow>()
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
