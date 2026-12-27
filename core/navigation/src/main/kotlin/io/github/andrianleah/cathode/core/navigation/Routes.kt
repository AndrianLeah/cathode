package io.github.andrianleah.cathode.core.navigation

import io.github.andrianleah.cathode.core.model.Channel
import io.github.andrianleah.cathode.core.model.Playlist
import kotlinx.serialization.Serializable

// The pages that others than their own feature open.

/** Where the app starts, and where Back leads from every other section. */
@Serializable
data object HomeRoute

/** What you search for, and what is found. */
@Serializable
data object SearchRoute

/** Signs in with a phone, then goes back to the page that opened it. */
@Serializable
data object SignInRoute

/** The accounts of this TV. */
@Serializable
data object AccountsRoute

/** What Cathode lets you set. */
@Serializable
data object SettingsRoute

/** The last crash, or any other problem, as a code for a phone. */
@Serializable
data object ReportRoute

/** A channel's own page. What the card that opens it knows comes along, so that it is there at once. */
@Serializable
data class ChannelRoute(
    val id: String,
    // What may be empty has a value of its own here: without one it would be a part of the route's path, which cannot be.
    val name: String = "",
    val subscribers: String = "",
    val pictureUrl: String = "",
) {
    constructor(channel: Channel) : this(channel.id, channel.title, channel.subscribers, channel.pictureUrl.orEmpty())

    val channel: Channel get() = Channel(id, name, subscribers, pictureUrl.ifEmpty { null })
}

/** A playlist's own page, in the same way. */
@Serializable
data class PlaylistRoute(val id: String, val title: String = "", val by: String = "", val count: String = "") {
    constructor(playlist: Playlist) : this(playlist.id, playlist.title, playlist.by, playlist.count.orEmpty())

    val playlist: Playlist get() = Playlist(id, title, by, count.ifEmpty { null }, pictureUrl = null)
}
