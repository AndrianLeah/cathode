package io.github.andrianleah.cathode

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import io.github.andrianleah.cathode.core.model.Updates
import kotlinx.coroutines.delay

/** What the pages show first comes before it: both ask the network. */
private const val AFTER_PAGES_MS = 3_000L

/** Looks for a newer version each time the [pages] show. How often it then asks is for [Updates] to say. */
internal suspend fun Updates.lookAsShown(pages: Lifecycle) = pages.repeatOnLifecycle(Lifecycle.State.STARTED) {
    delay(AFTER_PAGES_MS)
    look(asked = false)
}
