package io.github.andrianleah.cathode.core.feed

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlin.time.Duration.Companion.hours

/**
 * The loads of a page, one after the other: [begin] starts each in a scope of its own, and all that an older one still
 * brings ends with it. What it loaded is kept until it is out of date. [now] is in ms and never goes back.
 */
internal class Loads(private val scope: CoroutineScope, private val now: () -> Long, private val begin: (CoroutineScope) -> Unit) {
    private var current: CoroutineScope? = null
    private var startedAt = 0L
    private var expired = false

    fun start() {
        current?.cancel()
        startedAt = now()
        expired = false
        current = CoroutineScope(scope.coroutineContext + SupervisorJob(scope.coroutineContext[Job])).also(begin)
    }

    /** What is loaded is no longer so: it stays until it next shows. */
    fun expire() {
        expired = true
    }

    /** The page is on screen again: one that is out of date, or over an hour old, starts again. */
    fun onShown() {
        if (expired || now() - startedAt > KEPT_FOR) start()
    }

    private companion object {
        val KEPT_FOR = 1.hours.inWholeMilliseconds
    }
}
