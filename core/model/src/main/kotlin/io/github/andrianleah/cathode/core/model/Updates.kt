package io.github.andrianleah.cathode.core.model

import kotlinx.coroutines.flow.StateFlow

/** Newer versions of Cathode, from its own releases. */
interface Updates {
    val state: StateFlow<UpdateState>

    /** Asks whether there is a newer one. Only when [asked] by hand does it count anew after "Later", or twice in a day. */
    suspend fun look(asked: Boolean)

    /** From an [UpdateState.Offer]: downloads it and hands it to Android, which asks too. */
    fun update()

    /** Leaves the offer, and a download under way. */
    fun later()

    /** Opens the TV's settings where Cathode is allowed to install; [update] goes on by itself once it is. */
    fun openSettings()
}

sealed interface UpdateState {
    data object Unknown : UpdateState
    data object Looking : UpdateState
    data object UpToDate : UpdateState
    data object NoAnswer : UpdateState

    sealed interface Offer : UpdateState { val version: NewVersion }
    data class Ready(override val version: NewVersion) : Offer
    data class Downloading(override val version: NewVersion, val bytes: Long, val total: Long) : Offer
    data class NotAllowed(override val version: NewVersion) : Offer
    data class Installing(override val version: NewVersion) : Offer
    data class Failed(override val version: NewVersion) : Offer
}

/** A version that can be installed, as people read it, and what is new in it. */
data class NewVersion(val name: String, val changes: List<String>)
