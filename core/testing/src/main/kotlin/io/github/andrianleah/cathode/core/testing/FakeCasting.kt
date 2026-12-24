package io.github.andrianleah.cathode.core.testing

import io.github.andrianleah.cathode.core.model.Casting
import io.github.andrianleah.cathode.core.model.Linking
import io.github.andrianleah.cathode.core.model.WakePermission
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.transformWhile

/** Casting as a test says: the code, and the phone that enters it, come by [links]. */
class FakeCasting(
    linked: Boolean = false,
    wakes: Boolean = false,
    var permission: WakePermission = WakePermission.Granted,
) : Casting {
    override val linked = MutableStateFlow(linked)
    override val wakes = MutableStateFlow(wakes)

    /** What whoever waits in [link] is told; [fail] ends it as when no code comes. */
    val links = MutableSharedFlow<Linking>(extraBufferCapacity = 8)
    private val failures = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** How many times a page has asked for a code, and how many of those are still waiting. */
    var asked = 0
        private set
    var waiting = 0
        private set
    var unlinked = 0
        private set
    var settingsOpened = 0
        private set

    override fun link(): Flow<Linking> = flow {
        asked++
        waiting++
        try {
            merge(links, failures).transformWhile { told ->
                check(told is Linking) { "no code came" }
                if (told == Linking.Linked) linked.value = true
                emit(told)
                told != Linking.Linked
            }.collect { emit(it) }
        } finally {
            waiting--
        }
    }

    fun fail() = failures.tryEmit(Unit)

    override fun setLinked() {
        linked.value = true
    }

    override suspend fun unlink() {
        unlinked++
        linked.value = false
        wakes.value = false
    }

    override fun setWakes(on: Boolean) {
        wakes.value = on
    }

    override fun permission() = permission

    override fun openSettings() {
        settingsOpened++
    }
}
