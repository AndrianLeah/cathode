package io.github.andrianleah.cathode.core.model

import kotlinx.coroutines.flow.Flow

/** The service's search, and the searches made on this TV by who is signed in, who has those alone. */
interface Search {
    /** What [words] may go on to be, the likeliest first; asked without the account. */
    suspend fun suggestions(words: String): List<String>

    /**
     * What is found, like a page of [Feeds]; the first row has no title. A [quiet] search, as one while typing, is asked
     * without the account and written nowhere. Any other is one of the account's, and joins those of [past].
     */
    fun results(words: String, quiet: Boolean): Flow<List<CardRow<Card>>>

    /** The searches made here, the last one first. Neither this nor the two below asks the service: they never fail. */
    suspend fun past(): List<String>

    /** Has [words] among the past ones, first. */
    suspend fun keep(words: String)

    /** Takes [words] off the past ones of this TV; the service keeps its own. */
    suspend fun forget(words: String)
}
