package io.github.andrianleah.cathode.shell

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import io.github.andrianleah.cathode.core.designsystem.component.Rail
import io.github.andrianleah.cathode.core.designsystem.component.RailItem
import io.github.andrianleah.cathode.core.designsystem.component.isRepeated
import io.github.andrianleah.cathode.core.designsystem.token.Springs
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.navigation.FeatureEntry
import io.github.andrianleah.cathode.core.navigation.HomeRoute

/**
 * The app: its features' pages, and the rail over them. Pages know nothing of the rail: it opens on a Left that nothing
 * in the page used, and gives the focus back where it was.
 */
@Composable
fun Shell(features: Set<FeatureEntry>) {
    val navController = rememberNavController()
    val rail = rememberRailState(
        remember(features) { features.mapNotNull { it.railEntry }.sortedBy { it.order } }, navController,
    )
    val shown = navController.currentBackStackEntryAsState()
    val hasRail by remember(features) {
        val fullScreen = features.flatMap { it.fullScreen }
        derivedStateOf { fullScreen.none { shown.value?.destination?.hasRoute(it) == true } }
    }
    val page = remember { FocusRequester() }
    val focus = LocalFocusManager.current
    val close: () -> Unit = {
        rail.open = false
        page.requestFocus()
    }

    // Before the pages, so that theirs come first.
    BackHandler(enabled = !rail.atHome) { rail.goHome() }
    Box(Modifier.fillMaxSize().background(SysColor.background)) {
        NavHost(
            navController = navController,
            startDestination = HomeRoute,
            modifier = Modifier
                .onKeyEvent { event ->
                    val left = event.isPress(Key.DirectionLeft)
                    if (left && !focus.moveFocus(FocusDirection.Left) && !event.isRepeated && hasRail) rail.open = true
                    left
                }
                .focusRequester(page)
                .focusProperties { onEnter = { if (rail.open) cancelFocusChange() } }
                .focusGroup()
                .focusRestorer() // On a group of its own: it has its own onEnter.
                .focusGroup(),
            enterTransition = { fadeIn(Springs.defaultEffects()) },
            exitTransition = { fadeOut(Springs.defaultEffects()) },
        ) {
            features.forEach { feature -> with(feature) { register(navController) } }
        }
        AnimatedVisibility(hasRail, enter = fadeIn(Springs.defaultEffects()), exit = fadeOut(Springs.defaultEffects())) {
            Rail(
                items = rail.sections.map { RailItem(stringResource(it.label), it.icon, it.iconFilled) },
                selected = rail.sections.indexOf(rail.section),
                open = rail.open,
                onSelect = { index ->
                    close()
                    rail.go(rail.sections[index])
                },
                modifier = Modifier.onKeyEvent { event ->
                    event.isPress(Key.DirectionRight).also { right -> if (right) close() }
                },
            )
        }
        // Only there while the rail is open, so that it comes before any of the pages'.
        if (rail.open) BackHandler(onBack = close)
    }
}

private fun KeyEvent.isPress(wanted: Key) = type == KeyEventType.KeyDown && key == wanted
