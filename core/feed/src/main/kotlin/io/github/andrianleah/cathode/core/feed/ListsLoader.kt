package io.github.andrianleah.cathode.core.feed

import android.os.SystemClock
import android.util.Log
import io.github.andrianleah.cathode.core.model.Connection
import io.github.andrianleah.cathode.core.model.Video
import io.github.andrianleah.cathode.core.model.VideoList
import io.github.andrianleah.cathode.core.model.VideoRow
import io.github.andrianleah.cathode.core.model.cameBack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/** What the column of a page of lists has to show. */
sealed interface ListsState {
    data object Loading : ListsState
    data class Lists(val all: List<VideoList>) : ListsState
    data object Offline : ListsState
    data object Error : ListsState
}

/**
 * Loads a page of lists from [source] and keeps them for as long as [scope] lasts, each with its [videos] once those have
 * been asked for. The lists start again with all of theirs when they are out of date (see [Loads]); of what the player has
 * made [outdated], a list's videos do alone. Everything here runs on the scope's one thread.
 */
class ListsLoader(
    private val source: suspend () -> List<VideoList>,
    private val videos: (VideoList) -> Flow<List<VideoRow>>,
    outdated: Flow<VideoList.Kind>,
    private val connection: Connection,
    scope: CoroutineScope,
    private val now: () -> Long = SystemClock::elapsedRealtime,
) {
    private val shown = MutableStateFlow<ListsState>(ListsState.Loading)
    val state: StateFlow<ListsState> = shown.asStateFlow()

    private lateinit var own: CoroutineScope
    private val feeds = mutableMapOf<String, FeedLoader<Video>>()
    private val loads = Loads(scope, now) { own ->
        this.own = own
        feeds.clear()
        shown.value = ListsState.Loading
        own.launch { read() }
    }

    init {
        loads.start()
        scope.launch { outdated.collect(::expire) }
    }

    /** Starts again from nothing, lists and videos. */
    fun reload() = loads.start()

    /** The page is on screen again: lists that are out of date start again. */
    fun onShown() = loads.onShown()

    /** The videos of [list], asked for with the first call. */
    fun feed(list: VideoList): FeedLoader<Video> = feeds.getOrPut(list.id) { FeedLoader({ videos(list) }, connection, own, now) }

    /** The videos of [list] have shown: nothing there is new any more. */
    fun seen(list: VideoList) = shown.update { state ->
        if (state is ListsState.Lists) ListsState.Lists(state.all.map { if (it.id == list.id) it.copy(hasNew = false) else it }) else state
    }

    private fun expire(kind: VideoList.Kind) {
        val lists = (shown.value as? ListsState.Lists)?.all
        when {
            kind != VideoList.Kind.Channel -> lists?.filter { it.kind == kind }?.forEach { feeds[it.id]?.expire() }
            // Another channel is another list, on the page that has the channels: All is there even without any.
            lists == null || lists.any { it.kind == VideoList.Kind.All } -> loads.expire()
        }
    }

    private suspend fun read() {
        val lists = try {
            source()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("CathodeFeed", "The lists could not be read", e)
            null
        }
        when {
            lists != null -> shown.value = ListsState.Lists(lists)
            connection.cameBack(gone = { shown.value = ListsState.Offline }) -> reload()
            else -> shown.value = ListsState.Error
        }
    }
}
