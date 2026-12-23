package io.github.andrianleah.cathode.feature.search

import kotlinx.coroutines.flow.Flow

/** The TV's own recogniser. What it hears goes in no log. */
internal interface Ear {
    /** Whether this TV has one. */
    val isThere: Boolean

    /** Whether Android lets Cathode use the microphone. */
    val mayListen: Boolean

    /** Ends after [Heard.All], or fails with a [Deaf]. Leaving it lets the microphone go. */
    fun listen(): Flow<Heard>
}

internal sealed interface Heard {
    /** How loud it is, from 0 to 1. */
    data class Level(val share: Float) : Heard

    /** What was understood up to now, which may still change. */
    data class SoFar(val words: String) : Heard
    data class All(val words: String) : Heard
}

internal class Deaf(val why: Why) : Exception(why.name) {
    enum class Why { NotUnderstood, Offline, Broken }
}
