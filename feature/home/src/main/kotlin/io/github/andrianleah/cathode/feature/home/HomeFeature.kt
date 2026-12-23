package io.github.andrianleah.cathode.feature.home

import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.andrianleah.cathode.core.designsystem.R as Icons
import io.github.andrianleah.cathode.core.model.VideoOpener
import io.github.andrianleah.cathode.core.navigation.FeatureEntry
import io.github.andrianleah.cathode.core.navigation.HomeRoute
import io.github.andrianleah.cathode.core.navigation.RailEntry
import io.github.andrianleah.cathode.core.navigation.SignInRoute
import io.github.andrianleah.cathode.core.navigation.page

@Module
@InstallIn(SingletonComponent::class)
internal object HomeFeature {
    @Provides
    @IntoSet
    fun entry(opener: VideoOpener): FeatureEntry = object : FeatureEntry {
        override val railEntry =
            RailEntry(HomeRoute, R.string.home_name, Icons.drawable.symbol_home, Icons.drawable.symbol_home_filled, order = 2)

        override fun NavGraphBuilder.register(navController: NavController) {
            page<HomeRoute> {
                HomePage(hiltViewModel(), opener::open, onSignIn = dropUnlessResumed { navController.navigate(SignInRoute) })
            }
        }
    }
}
