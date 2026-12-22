package io.github.andrianleah.cathode.core.feed

import android.os.SystemClock
import android.util.Log
import io.github.andrianleah.cathode.core.model.Connection
import io.github.andrianleah.cathode.core.model.VideoRow
import io.github.andrianleah.cathode.core.model.plus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.hours

/** What a page of videos has to show. */
sealed interface FeedState {
    data object Loading : FeedState
    data class Rows(val rows: List<VideoRow>) : FeedState
    data object Offline : FeedState
    data object Error : FeedState
}

/**
 * Loads a page of rows from [source] and keeps it for as long as [scope] lasts: each part as it comes, more videos of a
 * row when asked, and the whole page again when the connection is back or the page has grown old. [now] is in ms and
 * never goes back. Everything here runs on the scope's one thread.
 */
class FeedLoader(
    private val source: () -> Flow<List<VideoRow>>,
    private val connection: Connection,
    private val scope: CoroutineScope,
    private val now: () -> Long = SystemClock::elapsedRealtime,
) {
    private val shown = MutableStateFlow<FeedState>(FeedState.Loading)
    val state: StateFlow<FeedState> = shown.asStateFlow()

    private var load = Load()

    init {
        load.start()
    }

    /** Starts the page again from nothing; what an older load still brings is dropped. */
    fun reload() {
        load.cancel()
        shown.value = FeedState.Loading
        load = Load()
        load.start()
    }

    /** Adds the next videos to the row at [row], unless it has no more or they are already on their way. */
    fun loadMore(row: Int) = load.more(row)

    /** The page is on screen again: one that is over an hour old starts again. */
    fun onShown() {
        if (now() - load.startedAt > KEPT_FOR) reload()
    }

    /** One load of the page, with all it asks for: they end together. */
    private inner class Load {
        val startedAt = now()
        private val own = CoroutineScope(scope.coroutineContext + SupervisorJob(scope.coroutineContext[Job]))
        private val rows = mutableListOf<VideoRow>()
        private val growing = mutableSetOf<Int>()

        fun start() {
            own.launch { page() }
        }

        fun cancel() = own.cancel()

        private suspend fun page() {
            source().catch { Log.w(TAG, "The page could not be read", it) }.collect { part ->
                // Rows are only ever added, and those already here may have grown since.
                rows += part.drop(rows.size)
                show()
            }
            if (rows.isNotEmpty()) return
            if (connection.online.first()) {
                shown.value = FeedState.Error
            } else {
                shown.value = FeedState.Offline
                connection.online.first { it }
                reload()
            }
        }

        fun more(row: Int) {
            if (rows.getOrNull(row)?.next == null || !growing.add(row)) return
            own.launch {
                try {
                    grow(row)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "More of a row could not be read", e)
                } finally {
                    growing -= row
                }
            }
        }

        /** The service may send pages that add nothing before one that does. */
        private suspend fun grow(row: Int) {
            repeat(PAGES_AT_ONCE) {
                val before = rows[row]
                val page = before.next?.load() ?: return
                // Without a connection the engine, too, answers that there are no more: the row keeps its next page.
                if (page.videos.isEmpty() && page.next == null && !connection.online.first()) return
                rows[row] = before + page
                show()
                if (rows[row].videos.size > before.videos.size) return
            }
        }

        private fun show() {
            if (rows.isNotEmpty()) shown.value = FeedState.Rows(rows.toList())
        }
    }

    private companion object {
        const val TAG = "CathodeFeed"
        const val PAGES_AT_ONCE = 5
        val KEPT_FOR = 1.hours.inWholeMilliseconds
    }
}
