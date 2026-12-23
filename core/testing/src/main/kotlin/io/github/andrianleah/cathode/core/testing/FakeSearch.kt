package io.github.andrianleah.cathode.core.testing

import io.github.andrianleah.cathode.core.model.Card
import io.github.andrianleah.cathode.core.model.CardRow
import io.github.andrianleah.cathode.core.model.Search
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** A search that finds what the test says, and remembers what it was asked. */
class FakeSearch(past: List<String> = emptyList()) : Search {
    /** Each search in turn: its words, and whether it was a quiet one. */
    val asked = mutableListOf<Pair<String, Boolean>>()
    val kept = past.toMutableList()
    var suggested: suspend (words: String) -> List<String> = { emptyList() }
    var found: (words: String) -> Flow<List<CardRow<Card>>> = { flowOf(emptyList()) }

    override suspend fun suggestions(words: String): List<String> = suggested(words)

    override fun results(words: String, quiet: Boolean): Flow<List<CardRow<Card>>> {
        asked += words to quiet
        if (!quiet) remember(words)
        return found(words)
    }

    override suspend fun past(): List<String> = kept.toList()
    override suspend fun keep(words: String) = remember(words)
    override suspend fun forget(words: String) {
        kept -= words
    }

    private fun remember(words: String) {
        kept -= words
        kept.add(0, words)
    }
}
