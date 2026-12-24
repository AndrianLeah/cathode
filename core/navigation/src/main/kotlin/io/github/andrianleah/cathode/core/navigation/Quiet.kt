package io.github.andrianleah.cathode.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest

/** This long after the last key, whoever holds the remote is only looking. */
private const val QUIET_MS = 2_000L

/**
 * Whether something may come over the pages by itself: not under the hand of somebody who is pressing keys. The shell
 * tells it of each key and has it [count]; none of that is read as a page is composed.
 */
@Stable
class Quiet {
    private val quiet = MutableStateFlow(false)
    private val restarts = MutableStateFlow(0)
    private var undisturbed = 0

    val now: StateFlow<Boolean> = quiet.asStateFlow()

    /** A key was pressed: it is counted anew from here. */
    fun pressed() {
        quiet.value = false
        restarts.value++
    }

    /** What the last key asked for may come at once, unless another key follows. */
    fun expected() {
        quiet.value = true
    }

    /** Counts for as long as it runs, which is while the pages are in front. */
    suspend fun count() {
        try {
            restarts.collectLatest {
                delay(QUIET_MS)
                if (undisturbed == 0) quiet.value = true
            }
        } finally {
            quiet.value = false
        }
    }

    internal fun disturb(may: Boolean) {
        undisturbed += if (may) -1 else 1
        pressed()
    }
}

val LocalQuiet = staticCompositionLocalOf { Quiet() }

/** As long as it is there nothing comes by itself: whoever reads a code, speaks or types elsewhere presses no key here. */
@Composable
fun Undisturbed() {
    val quiet = LocalQuiet.current
    DisposableEffect(quiet) {
        quiet.disturb(may = false)
        onDispose { quiet.disturb(may = true) }
    }
}
