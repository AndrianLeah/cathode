package io.github.andrianleah.cathode.core.testing

import io.github.andrianleah.cathode.core.model.Connection
import kotlinx.coroutines.flow.MutableStateFlow

/** A connection that comes and goes as a test says. */
class FakeConnection(online: Boolean = true) : Connection {
    override val online = MutableStateFlow(online)
}
