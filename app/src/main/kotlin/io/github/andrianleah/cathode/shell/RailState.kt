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
import io.github.andrianleah.cathode.core.model.AccountsState
import io.github.andrianleah.cathode.core.navigation.AccountsRoute
import io.github.andrianleah.cathode.core.navigation.HomeRoute
import io.github.andrianleah.cathode.core.navigation.RailEntry
import io.github.andrianleah.cathode.core.navigation.SearchRoute
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.runningReduce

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

    /** Shows the first page of Search, also from one that was opened there. */
    fun goSearch() {
        go(sections.find { it.route == SearchRoute } ?: return)
        navController.popBackStack(SearchRoute, inclusive = false)
    }

    /**
     * Starts the pages again, each as it shows, when they are no longer those of who is signed in: for another account,
     * or for the same one after the service had stopped taking its sign-in.
     */
    suspend fun follow(accounts: Flow<AccountsState>) {
        accounts.filterIsInstance<AccountsState.Known>().runningReduce { before, now ->
            if (before.current?.id != now.current?.id || (before.expired && !now.expired)) {
                val removed = now.all.size < before.all.size
                when {
                    section.route != AccountsRoute -> restart(section)
                    removed && now.current != null -> forget() // You are still at it: the page shows who is left.
                    else -> restart(sections.first { it.route == HomeRoute })
                }
            }
            now
        }.collect()
    }

    /** Shows [at] as if for the first time, and so every other section when it is next opened. */
    private fun restart(at: RailEntry) {
        forget()
        navController.navigate(at.route) { popUpTo(section.route) { inclusive = true } }
        chosen = sections.indexOf(at)
    }

    /**
     * Ends what the sections that do not show have kept, as the next change of page ends. By way of each: with
     * `clearBackStack` the first page of the app would be forgotten, but never ended, and go on loading unseen.
     */
    private fun forget() = (sections - section).forEach {
        navController.navigate(it.route) { restoreState = true }
        navController.popBackStack(it.route, inclusive = true)
    }
}
