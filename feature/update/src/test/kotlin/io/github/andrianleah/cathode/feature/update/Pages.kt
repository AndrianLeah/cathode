package io.github.andrianleah.cathode.feature.update

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.model.AppVersion
import io.github.andrianleah.cathode.core.model.NewVersion
import io.github.andrianleah.cathode.core.model.Updates
import io.github.andrianleah.cathode.core.navigation.LocalOverPages
import io.github.andrianleah.cathode.core.navigation.LocalQuiet
import io.github.andrianleah.cathode.core.navigation.OverPages
import io.github.andrianleah.cathode.core.navigation.Quiet
import io.github.andrianleah.cathode.core.navigation.under
import io.github.andrianleah.cathode.core.testing.FakeScreen
import io.github.andrianleah.cathode.core.testing.TvRule

/** What is new in the drawings' version. */
internal val changes = listOf(
    "Videos start sooner on slow connections.", "Comments open without stopping the video.", "Captions in Japanese show in the right place.",
)
internal val next = NewVersion("1.1", changes)

/** The question over [pages], in what the shell gives both: [quiet], counted from the last key while the [screen] shows. */
@Composable
internal fun Pages(updates: Updates, quiet: Quiet, screen: FakeScreen, pages: @Composable () -> Unit) = CathodeTheme {
    val over = remember { OverPages() }
    CompositionLocalProvider(LocalLifecycleOwner provides screen, LocalQuiet provides quiet, LocalOverPages provides over) {
        LaunchedEffect(screen) { screen.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { quiet.count() } }
        Box(Modifier.fillMaxSize().onPreviewKeyEvent { if (it.type == KeyEventType.KeyDown) quiet.pressed(); false }) {
            Box(Modifier.under(over)) { pages() }
            UpdateQuestion(updates, AppVersion("1.0"))
        }
    }
}

/** Goes on for [ms], and the frames it takes to show what that brings. */
internal fun TvRule.after(ms: Long) {
    compose.waitForIdle()
    compose.mainClock.advanceTimeBy(ms + 50)
    compose.waitForIdle()
}
