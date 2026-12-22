package io.github.andrianleah.cathode.core.model

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/** Whether the TV is online. */
interface Connection {
    /** The present state first, then each change. */
    val online: Flow<Boolean>
}

/**
 * For what could not be read: false if the TV is online, so that asking again would not help. Else it says that the
 * connection is [gone], and returns true once it is back.
 */
suspend fun Connection.cameBack(gone: () -> Unit): Boolean {
    if (online.first()) return false
    gone()
    return online.first { it }
}
