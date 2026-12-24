package io.github.andrianleah.cathode.core.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder

/**
 * What a feature gives the shell. Each feature binds its own into the app's set (`@Provides @IntoSet`), so adding a page
 * changes no other module. A page takes the focus when it shows, and saves where it was.
 */
interface FeatureEntry {
    /** The feature's place on the rail; null when it is only reached from another page. */
    val railEntry: RailEntry? get() = null

    /** Adds the feature's pages to the app's navigation. */
    fun NavGraphBuilder.register(navController: NavController) = Unit

    /** What the feature has to ask whichever page shows, over that and over the rail: in [StandsOver]. */
    @Composable
    fun Over() = Unit
}

/** An item of the rail, and the page it opens. [order] is its place in the drawings, from the top. */
data class RailEntry(
    val route: Any,
    @param:StringRes val label: Int,
    @param:DrawableRes val icon: Int,
    @param:DrawableRes val iconFilled: Int,
    val order: Int,
)
