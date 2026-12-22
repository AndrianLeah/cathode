package io.github.andrianleah.cathode.core.model

import kotlinx.coroutines.flow.Flow

/** Whether the TV is online. */
interface Connection {
    /** The present state first, then each change. */
    val online: Flow<Boolean>
}
