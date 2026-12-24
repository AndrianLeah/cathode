package io.github.andrianleah.cathode.core.testing

import io.github.andrianleah.cathode.core.model.UpdateState
import io.github.andrianleah.cathode.core.model.Updates
import kotlinx.coroutines.flow.MutableStateFlow

/** Updates that stand where a test puts them, and count what was asked of them. */
class FakeUpdates(state: UpdateState = UpdateState.Unknown) : Updates {
    override val state = MutableStateFlow(state)

    /** Each look, as it was asked: true by hand. */
    val looks = mutableListOf<Boolean>()
    var updates = 0
        private set
    var laters = 0
        private set
    var settingsOpened = 0
        private set

    override suspend fun look(asked: Boolean) {
        looks += asked
    }

    override fun update() {
        updates++
    }

    override fun later() {
        laters++
    }

    override fun openSettings() {
        settingsOpened++
    }
}
