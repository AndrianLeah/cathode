package io.github.andrianleah.cathode.core.testing

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry

/** Whether the page of a test shows, as Android tells it: it does, until the test [leave]s it. */
class FakeScreen : LifecycleOwner {
    override val lifecycle = LifecycleRegistry(this).apply { currentState = Lifecycle.State.RESUMED }

    /** Another app covers it, or Android's settings. */
    fun leave() {
        lifecycle.currentState = Lifecycle.State.CREATED
    }

    fun comeBack() {
        lifecycle.currentState = Lifecycle.State.RESUMED
    }
}
