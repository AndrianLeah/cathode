package io.github.andrianleah.cathode.feature.live

import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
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
import io.github.andrianleah.cathode.core.navigation.page
import kotlinx.serialization.Serializable

@Module
@InstallIn(SingletonComponent::class)
internal object LiveFeature {
    @Provides
    @IntoSet
    fun entry(opener: VideoOpener): FeatureEntry = object : FeatureEntry {
        override val railEntry = RailEntry(
            LiveRoute, R.string.live_name, Icons.drawable.symbol_live_tv, Icons.drawable.symbol_live_tv_filled, order = 4,
        )

        override fun NavGraphBuilder.register(navController: NavController) {
            page<LiveRoute> { LivePage(hiltViewModel<LiveViewModel>().feed, opener::open) }
        }
    }
}

@Serializable
internal data object LiveRoute
