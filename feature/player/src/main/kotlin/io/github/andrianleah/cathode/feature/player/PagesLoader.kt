package io.github.andrianleah.cathode.feature.player

import io.github.andrianleah.cathode.core.model.Pages
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** What has come of a list that comes a page at a time. */
internal sealed interface Listed<out T> {
    data object Loading : Listed<Nothing>

    /** Not even its first page came. */
    data object Failed : Listed<Nothing>

    /** [more]: there may be others after these. */
    data class Items<out T>(val items: List<T>, val more: Boolean) : Listed<T>
}

/** So many pages in a row can have nothing new before it stops, until it is asked again. */
private const val EMPTY_PAGES = 5

/** Loads a list from its [first] page on, each item once, by its [id]: what follows can bring some of them again. */
internal class PagesLoader<T>(private val first: Pages<T>, private val scope: CoroutineScope, private val id: (T) -> Any) {
    private val listed = MutableStateFlow<Listed<T>>(Listed.Loading)
    val state: StateFlow<Listed<T>> = listed.asStateFlow()

    private val seen = mutableSetOf<Any>()
    private var next: Pages<T>? = first
    private var loading: Job? = null

    /** Asks for the first page, also again after it had failed. */
    fun reload() {
        if (listed.value is Listed.Items) return
        listed.value = Listed.Loading
        load()
    }

    /** Asks for what follows, if anything does and it is not on its way. */
    fun more() {
        if (listed.value is Listed.Items) load()
    }

    private fun load() {
        if (next == null || loading?.isActive == true) return
        loading = scope.launch {
            val had = (listed.value as? Listed.Items)?.items.orEmpty()
            try {
                var new = emptyList<T>()
                var pages = 0
                while (new.isEmpty() && pages++ < EMPTY_PAGES) {
                    val page = (next ?: break).load()
                    next = page.next
                    new = page.items.filter { seen.add(id(it)) }
                }
                listed.value = Listed.Items(had + new, more = next != null)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // What is there stays, and the next step asks again.
                if (listed.value is Listed.Loading) listed.value = Listed.Failed
            }
        }
    }
}
