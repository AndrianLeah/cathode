package io.github.andrianleah.cathode.core.feed

import android.util.Log
import io.github.andrianleah.cathode.core.model.Card
import io.github.andrianleah.cathode.core.model.CardRow
import io.github.andrianleah.cathode.core.model.plus
import kotlinx.coroutines.CancellationException

/** The service may send pages that add nothing before one that does: how many to read for one that does. */
private const val PAGES_AT_ONCE = 5

/** This row with its next cards, as far as they could be read: what fails leaves it where it was, to be asked again. */
suspend fun <T : Card> CardRow<T>.longer(online: suspend () -> Boolean = { true }): CardRow<T> {
    var row = this
    try {
        repeat(PAGES_AT_ONCE) {
            val page = row.next?.load() ?: return row
            // Without a connection the engine, too, answers that there are no more: the row keeps its next page.
            if (page.cards.isEmpty() && page.next == null && !online()) return row
            row += page
            if (row.cards.size > cards.size) return row
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("CathodeFeed", "More of a row could not be read", e)
    }
    return row
}
