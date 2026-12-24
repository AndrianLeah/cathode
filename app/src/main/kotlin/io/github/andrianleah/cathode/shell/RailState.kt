package io.github.andrianleah.cathode.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigation.NavController
import io.github.andrianleah.cathode.core.model.AccountsState
import io.github.andrianleah.cathode.core.navigation.AccountsRoute
import io.github.andrianleah.cathode.core.navigation.HomeRoute
import io.github.andrianleah.cathode.core.navigation.RailEntry
import io.github.andrianleah.cathode.core.navigation.SearchRoute
import io.github.andrianleah.cathode.core.navigation.SettingsRoute
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.merge
import java.util.Locale

/** The state of the rail over [sections], whose pages are made in [language], kept when the app has to stop. */
@Composable
internal fun rememberRailState(
    sections: List<RailEntry>, navController: NavController, language: StateFlow<Locale>,
): RailState {
    val home = sections.first { it.route == HomeRoute }
    return rememberSaveable(
        sections, navController,
        saver = listSaver<RailState, Any>(save = { listOf(it.section.order, it.madeIn) }, restore = { (order, madeIn) ->
            RailState(sections, navController, sections.find { it.order == order } ?: home, madeIn as String)
        }),
    ) { RailState(sections, navController, home, language.value.toLanguageTag()) }
}

/**
 * Whether the rail is open, and which section the app is in: a section's own pages can lead deeper into it. [madeIn] is
 * the language that the pages asked the service in.
 */
@Stable
internal class RailState(
    val sections: List<RailEntry>,
    private val navController: NavController,
    section: RailEntry,
    madeIn: String,
) {
    var madeIn = madeIn
        private set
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
     * or for the same one after the service had stopped taking its sign-in. So too when the service's words in them are
     * in another language, also one that came while the app was away. An account can bring another language: both are
     * looked at together, and the pages start again once.
     */
    suspend fun follow(accounts: StateFlow<AccountsState>, language: StateFlow<Locale>) {
        var before: AccountsState.Known? = null
        merge(accounts, language).collect {
            val was = before
            val now = accounts.value as? AccountsState.Known ?: was
            before = now
            val speaks = language.value.toLanguageTag()
            val translated = speaks != madeIn
            madeIn = speaks
            when {
                was != null && now != null && (was.current?.id != now.current?.id || (was.expired && !now.expired)) -> when {
                    section.route != AccountsRoute -> restart(section)
                    // You are still at it: the page shows who is left.
                    now.all.size < was.all.size && now.current != null -> forget()
                    else -> goHomeAnew()
                }
                // All words are Cathode's own there: they have changed already, under the one who changed them.
                translated && (section.route == SettingsRoute || section.route == AccountsRoute) -> forget()
                translated -> restart(section)
            }
        }
    }

    private fun goHomeAnew() = restart(sections.first { it.route == HomeRoute })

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
