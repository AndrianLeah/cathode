package io.github.andrianleah.cathode.feature.search

/** Words to search for; [past] ones were searched for on this TV before. */
internal data class Suggestion(val text: String, val past: Boolean)

/** As many as the keyboard has lines. */
private const val MOST = 4

/** As many past ones among them, once you type. */
private const val MOST_PAST = 2

/**
 * What to suggest while [words] are typed: of the [past] searches those that begin with them, then what the [service]
 * suggests. With nothing typed, the last past ones.
 */
internal fun suggest(words: String, past: List<String>, service: List<String>): List<Suggestion> {
    if (words.isBlank()) return past.take(MOST).map { Suggestion(it, past = true) }
    val yours = past.filter { it.goesOnFrom(words) }.take(MOST_PAST).map { Suggestion(it, past = true) }
    return (yours + service.map { Suggestion(it, past = false) }).distinctBy { it.text.lowercase() }.take(MOST)
}

internal fun String.goesOnFrom(words: String): Boolean = startsWith(words.trimStart(), ignoreCase = true)

/** How many of this suggestion's letters are those of [words], from the first on. */
internal fun Suggestion.typedOf(words: String): Int = text.commonPrefixWith(words.trimStart(), ignoreCase = true).length
