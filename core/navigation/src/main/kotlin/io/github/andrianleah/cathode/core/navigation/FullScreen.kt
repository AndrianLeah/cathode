package io.github.andrianleah.cathode.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

/** Whether a page has the whole screen for itself; the shell gives it to the pages, and heeds it. */
@Stable
class FullScreen {
    internal var takers by mutableIntStateOf(0)
    val taken: Boolean get() = takers > 0
}

val LocalFullScreen = staticCompositionLocalOf { FullScreen() }

/**
 * As long as it is there the page has the whole screen: the rail does not stand beside it, nor does it open, and nothing
 * comes over it by itself.
 */
@Composable
fun TakeFullScreen() {
    Undisturbed()
    val screen = LocalFullScreen.current
    DisposableEffect(screen) {
        screen.takers++
        onDispose { screen.takers-- }
    }
}
