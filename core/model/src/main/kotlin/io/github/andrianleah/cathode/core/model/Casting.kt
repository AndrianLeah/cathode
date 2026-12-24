package io.github.andrianleah.cathode.core.model

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** Casting from a phone to this TV. All of it is the TV's own, whoever is signed in. */
interface Casting {
    /** Whether a phone has been linked. */
    val linked: StateFlow<Boolean>

    /** Whether a cast is to open Cathode while the TV shows something else; what Android says of it is [permission]. */
    val wakes: StateFlow<Boolean>

    /** The code to enter on a phone, then that one has come. This TV listens meanwhile. Fails when no code comes. */
    fun link(): Flow<Linking>

    /** For whoever has entered the code, though the phone has not come yet. */
    fun setLinked()

    /** Every phone needs a new code from now on; [wakes] goes off. */
    suspend fun unlink()

    fun setWakes(on: Boolean)
    fun permission(): WakePermission

    /** Opens the TV's settings where the permission is given. */
    fun openSettings()
}

sealed interface Linking {
    /** Four groups of three digits, "482 917 306 554". */
    data class Code(val text: String) : Linking
    data object Linked : Linking
}

/** [Unavailable] on a TV that has no screen to give it on. */
enum class WakePermission { Granted, Missing, Unavailable }
