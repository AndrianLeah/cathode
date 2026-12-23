package io.github.andrianleah.cathode.feature.search

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** An ear that hears what the test [says]. */
internal class FakeEar(override val isThere: Boolean = true, override var mayListen: Boolean = true) : Ear {
    private var said = Channel<Heard>(Channel.UNLIMITED)

    /** Whether it has the microphone, and how often it was asked to listen. */
    var listens = false
        private set
    var times = 0
        private set

    fun says(vararg heard: Heard) = heard.forEach { said.trySend(it) }

    fun fails(why: Deaf.Why) {
        said.close(Deaf(why))
    }

    override fun listen(): Flow<Heard> = flow {
        times++
        listens = true
        said = Channel(Channel.UNLIMITED)
        try {
            for (heard in said) emit(heard)
        } finally {
            listens = false
        }
    }
}
