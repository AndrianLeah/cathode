package io.github.andrianleah.cathode.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigation.NavController
import io.github.andrianleah.cathode.core.navigation.HomeRoute
import io.github.andrianleah.cathode.core.navigation.RailEntry

/** The state of the rail over [sections], kept when the app has to stop. */
@Composable
internal fun rememberRailState(sections: List<RailEntry>, navController: NavController): RailState {
    val home = sections.first { it.route == HomeRoute }
    return rememberSaveable(
        sections, navController,
        saver = Saver(save = { it.section.order }, restore = { order ->
            RailState(sections, navController, sections.find { it.order == order } ?: home)
        }),
    ) { RailState(sections, navController, home) }
}

/** Whether the rail is open, and which section the app is in: a section's own pages can lead deeper into it. */
@Stable
internal class RailState(
    val sections: List<RailEntry>,
    private val navController: NavController,
    section: RailEntry,
) {
    var open by mutableStateOf(false)

    private var chosen by mutableIntStateOf(sections.indexOf(section))
    val section: RailEntry get() = sections[chosen]

    val atHome: Boolean get() = section.route == HomeRoute

    fun goHome() = go(sections.first { it.route == HomeRoute })

    /** Shows [to] as it was left. Sections stand side by side, never one on another: each keeps its own way back. */
    fun go(to: RailEntry) {
        if (to == section) return
        navController.navigate(to.route) {
            popUpTo(section.route) {
                inclusive = true
                saveState = true
            }
            restoreState = true
        }
        chosen = sections.indexOf(to)
    }
}
