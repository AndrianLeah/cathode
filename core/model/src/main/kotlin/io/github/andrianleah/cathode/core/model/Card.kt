package io.github.andrianleah.cathode.core.model

/** What a row can hold: a [Video], a [Channel] or a [Playlist]. No two of one kind have the same [id]. */
sealed interface Card {
    val id: String
    val title: String
    val pictureUrl: String?
}

/** A channel; [title] is its name, and [subscribers] how many it has, in the service's words ("1.26M subscribers") or empty. */
data class Channel(
    override val id: String,
    override val title: String,
    val subscribers: String,
    override val pictureUrl: String?,
) : Card

/** A playlist; [by] is whose it is, and [count] how many videos it has, in the service's words ("17 videos"), if it says. */
data class Playlist(
    override val id: String,
    override val title: String,
    val by: String,
    val count: String?,
    override val pictureUrl: String?,
) : Card

/** A row of a page; [next] is null when the service has no more of it. Titles and cards may repeat on a page. */
data class CardRow<out T : Card>(val title: String, val cards: List<T>, val next: NextPage<T>? = null)

/** More of a row, and where to ask for what comes after it. A page may be empty and still have a next one. */
data class CardPage<out T : Card>(val cards: List<T>, val next: NextPage<T>?)

/** The rest of a row, read when asked for. */
fun interface NextPage<out T : Card> {
    /** Fails with the engine's error when the page cannot be read. */
    suspend fun load(): CardPage<T>
}

/** This row, longer by [page]. The cards it already has are left out, and those it shows keep their places. */
operator fun <T : Card> CardRow<T>.plus(page: CardPage<T>): CardRow<T> {
    val known = cards.mapTo(mutableSetOf()) { it::class to it.id }
    return copy(cards = cards + page.cards.filter { known.add(it::class to it.id) }, next = page.next)
}
