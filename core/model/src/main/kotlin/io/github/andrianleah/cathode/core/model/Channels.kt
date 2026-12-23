package io.github.andrianleah.cathode.core.model

import kotlinx.coroutines.flow.Flow

/** The channels' own pages, and which of them who is signed in subscribes to. Ask on the main thread. */
interface Channels {
    /** The rows of [channel]'s page; like a page of [Feeds] in all else. */
    fun rows(channel: Channel): Flow<List<CardRow<Card>>>

    /** Whether who is signed in subscribes to [channel]: null with nobody signed in, and until it is known. */
    fun subscribed(channel: Channel): Flow<Boolean?>

    /** Shows at once in [subscribed]; what the service does not take goes back. Before it is known nothing is asked. */
    fun setSubscribed(channel: Channel, subscribed: Boolean)
}
