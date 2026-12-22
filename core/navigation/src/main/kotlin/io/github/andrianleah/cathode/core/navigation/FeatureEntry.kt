package io.github.andrianleah.cathode.core.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import kotlin.reflect.KClass

/**
 * What a feature gives the shell. Each feature binds its own into the app's set (`@Provides @IntoSet`), so adding a page
 * changes no other module. A page takes the focus when it shows, and saves where it was.
 */
interface FeatureEntry {
    /** The feature's place on the rail; null when it is only reached from another page. */
    val railEntry: RailEntry? get() = null

    /** The routes of those of its pages that take the whole screen: the rail neither stands beside them nor opens. */
    val fullScreen: Set<KClass<*>> get() = emptySet()

    /** Adds the feature's pages to the app's navigation. */
    fun NavGraphBuilder.register(navController: NavController)
}

/** An item of the rail, and the page it opens. [order] is its place in the drawings, from the top. */
data class RailEntry(
    val route: Any,
    @param:StringRes val label: Int,
    @param:DrawableRes val icon: Int,
    @param:DrawableRes val iconFilled: Int,
    val order: Int,
)
