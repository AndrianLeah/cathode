package io.github.andrianleah.cathode.feature.library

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
import io.github.andrianleah.cathode.core.navigation.RailEntry
import io.github.andrianleah.cathode.core.navigation.SignInRoute
import io.github.andrianleah.cathode.core.navigation.page
import kotlinx.serialization.Serializable

@Module
@InstallIn(SingletonComponent::class)
internal object LibraryFeature {
    @Provides
    @IntoSet
    fun entry(opener: VideoOpener): FeatureEntry = object : FeatureEntry {
        override val railEntry = RailEntry(
            LibraryRoute, R.string.library_name, Icons.drawable.symbol_video_library,
            Icons.drawable.symbol_video_library_filled, order = 5,
        )

        override fun NavGraphBuilder.register(navController: NavController) {
            page<LibraryRoute> {
                LibraryPage(
                    hiltViewModel(), opener::open, onSignIn = dropUnlessResumed { navController.navigate(SignInRoute) },
                )
            }
        }
    }
}

@Serializable
internal data object LibraryRoute
