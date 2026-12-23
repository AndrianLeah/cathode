package io.github.andrianleah.cathode.core.engine

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * One thing you can change on the service, which has it as [known]. What you want shows at once and the service hears of
 * it after ([ask]), of one change at a time and of the last word only; what it does not take goes back to what it was.
 * Called on [scope]'s one thread.
 */
internal class Wish<T>(
    private var known: T,
    private val scope: CoroutineScope,
    private val show: (T) -> Unit,
    private val ask: suspend (from: T, to: T) -> Unit,
) {
    var wanted = known
        private set
    var isWaiting = false
        private set

    fun set(value: T) {
        want(value)
        if (isWaiting) return
        isWaiting = true
        scope.launch {
            while (wanted != known) send(wanted)
            isWaiting = false
        }
    }

    /** The service says it is [value]. While yours is on its way to it, it does not know of that yet. */
    fun learn(value: T) {
        if (isWaiting) return
        known = value
        want(value)
    }

    private suspend fun send(value: T) {
        try {
            ask(known, value)
            known = value
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("CathodeWish", "The service did not take it: ${e.javaClass.simpleName}")
            if (wanted == value) want(known)
        }
    }

    private fun want(value: T) {
        wanted = value
        show(value)
    }
}
