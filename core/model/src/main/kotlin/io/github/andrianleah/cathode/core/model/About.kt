package io.github.andrianleah.cathode.core.model

import kotlinx.coroutines.flow.Flow

/** What the service says of a video beyond its card, in its own words; what it does not say is null. */
data class About(
    val channel: Channel?,
    val likes: String?,
    val views: Figure?,
    val published: Figure?,
    /** Empty when there is none. */
    val description: String,
    /** Null when they are turned off. */
    val comments: Pages<Comment>?,
    /** Only of a stream that is live, or about to be: what is written from when it is collected on, without an end. */
    val chat: Flow<ChatMessage>?,
)

/** A sentence of the service, and what in it is the figure: "2.3M" of "2.3M views"; null when that cannot be told apart. */
data class Figure(val text: String, val value: String?)

/** A list that comes a page at a time. */
fun interface Pages<out T> {
    /** The first of them; it throws when it cannot be had, and can be asked for again. */
    suspend fun load(): Page<T>
}

/** Some of a list, and the rest of it; null after the last. */
data class Page<out T>(val items: List<T>, val next: Pages<T>?)

/** What somebody wrote about a video; [author], [age] and [likes] are empty when they are not known. */
data class Comment(
    val id: String,
    val author: String,
    val pictureUrl: String?,
    val age: String,
    val text: String,
    val likes: String,
    val replies: Replies?,
)

/** The answers to a comment; [count] is the service's sentence, "24 replies". */
data class Replies(val count: String, val pages: Pages<Comment>)

/** What somebody wrote in the chat of a stream; [author] is empty when it is not known. */
data class ChatMessage(val id: String, val author: String, val pictureUrl: String?, val text: String)
