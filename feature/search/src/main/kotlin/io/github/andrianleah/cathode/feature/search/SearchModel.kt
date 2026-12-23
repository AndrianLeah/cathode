package io.github.andrianleah.cathode.feature.search

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.andrianleah.cathode.core.feed.FeedLoader
import io.github.andrianleah.cathode.core.feed.FeedState
import io.github.andrianleah.cathode.core.model.Card
import io.github.andrianleah.cathode.core.model.Connection
import io.github.andrianleah.cathode.core.model.Search
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.IOException
import java.text.BreakIterator
import javax.inject.Inject

/** Past these no letter is typed: nothing is searched for with more. */
internal const val MOST_LETTERS = 200

/** What was found with [words]. */
internal class Found(val words: String, val feed: FeedLoader<Card>, private val scope: CoroutineScope) {
    /** Nothing more of it is loaded. */
    fun end() = scope.cancel()
}

/** What you are at. */
internal enum class Stage {
    /** At the keyboard, with what the words find under it. */
    Typing,
    Results,
}

/**
 * What you type, and what comes of it: suggestions and results, asked for once you stop, without your account. What newer
 * words bring takes the place of what older ones did, and until it comes that stays. A search you mean, instead, is made at
 * once and with your account, and is on the page before it has found anything.
 */
@HiltViewModel
internal class SearchModel @Inject constructor(
    private val search: Search,
    private val connection: Connection,
    private val saved: SavedStateHandle,
) : ViewModel() {
    val words: StateFlow<String> = saved.getStateFlow(WORDS, "")
    val stage: StateFlow<Stage> = saved.getStateFlow(STAGE, Stage.Typing)

    private var past = emptyList<String>()

    /** What the service suggested last. */
    private var service = emptyList<String>()
    private val offered = MutableStateFlow(emptyList<Suggestion>())
    val suggestions: StateFlow<List<Suggestion>> = offered.asStateFlow()

    private val shown = MutableStateFlow<Found?>(null)

    /** The results of the last search you meant, or of the last words since that brought any; null with nothing typed. */
    val found: StateFlow<Found?> = shown.asStateFlow()

    init {
        // Android had stopped the app at these results.
        if (stage.value == Stage.Results) show(find(words.value, quiet = true))
        viewModelScope.launch {
            past = search.past()
            words.collectLatest(::suggestFor)
        }
        viewModelScope.launch {
            combine(words, stage) { words, stage -> words.trim().takeIf { stage == Stage.Typing } }
                .distinctUntilChanged().collectLatest { if (it != null) findAsTyped(it) }
        }
    }

    fun type(text: String) {
        val longer = words.value + text
        if (longer.length <= MOST_LETTERS) saved[WORDS] = longer
    }

    /** Has [text] in place of the words. */
    fun rewrite(text: String) {
        saved[WORDS] = text.take(MOST_LETTERS)
    }

    /** Takes the last letter away, with its accents, or a whole emoji. */
    fun erase() {
        val letters = BreakIterator.getCharacterInstance().apply { setText(words.value) }
        letters.last()
        saved[WORDS] = words.value.take(letters.previous().coerceAtLeast(0))
    }

    /** Searches for [words], and goes to what that finds. */
    fun choose(words: String) {
        val meant = words.trim().take(MOST_LETTERS)
        if (meant.isEmpty()) return
        show(find(meant, quiet = false))
        saved[WORDS] = meant
        saved[STAGE] = Stage.Results
    }

    /** Goes to what the words have found, which stays as it is, or else searches for them. */
    fun toResults() {
        val typed = words.value.trim()
        if (typed.isEmpty() || typed != shown.value?.words) return choose(typed)
        saved[STAGE] = Stage.Results
        viewModelScope.launch { search.keep(typed) }
    }

    /** Goes back to the words, to change them. */
    fun toKeyboard() {
        saved[STAGE] = Stage.Typing
        viewModelScope.launch { readPast() }
    }

    /** Takes a past search off this TV. */
    fun forget(gone: Suggestion) {
        viewModelScope.launch {
            search.forget(gone.text)
            readPast()
        }
    }

    private suspend fun readPast() {
        past = search.past()
        offer()
    }

    private suspend fun suggestFor(words: String) {
        if (words.isBlank()) service = emptyList()
        else {
            delay(SUGGEST_AFTER_MS)
            service = try {
                search.suggestions(words)
            } catch (e: IOException) {
                Log.w(TAG, "No suggestions: ${e.javaClass.simpleName}")
                service.filter { it.goesOnFrom(words) }
            }
        }
        offer()
    }

    private fun offer() {
        offered.value = suggest(words.value, past, service)
    }

    /** Has what is found with [words] on the page as soon as there is something. */
    private suspend fun findAsTyped(words: String) {
        if (words.isEmpty()) return show(null)
        if (words == shown.value?.words) return
        delay(SEARCH_AFTER_MS)
        val newer = find(words, quiet = true)
        try {
            newer.feed.state.first { it is FeedState.Rows }
            show(newer)
        } finally {
            if (shown.value != newer) newer.end()
        }
    }

    private fun find(words: String, quiet: Boolean): Found {
        val scope = CoroutineScope(viewModelScope.coroutineContext + SupervisorJob(viewModelScope.coroutineContext[Job]))
        return Found(words, FeedLoader({ search.results(words, quiet) }, connection, scope), scope)
    }

    private fun show(newer: Found?) {
        shown.value?.end()
        shown.value = newer
    }

    private companion object {
        const val TAG = "CathodeSearch"
        const val WORDS = "words"
        const val STAGE = "stage"
        const val SUGGEST_AFTER_MS = 150L
        const val SEARCH_AFTER_MS = 500L
    }
}
