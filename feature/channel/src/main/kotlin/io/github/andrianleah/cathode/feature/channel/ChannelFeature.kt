package io.github.andrianleah.cathode.feature.channel

import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.andrianleah.cathode.core.model.VideoOpener
import io.github.andrianleah.cathode.core.navigation.ChannelRoute
import io.github.andrianleah.cathode.core.navigation.FeatureEntry
import io.github.andrianleah.cathode.core.navigation.PlaylistRoute
import io.github.andrianleah.cathode.core.navigation.open
import io.github.andrianleah.cathode.core.navigation.page

@Module
@InstallIn(SingletonComponent::class)
internal object ChannelFeature {
    @Provides
    @IntoSet
    fun entry(opener: VideoOpener): FeatureEntry = object : FeatureEntry {
        override fun NavGraphBuilder.register(navController: NavController) {
            page<ChannelRoute> { ChannelPage(hiltViewModel()) { navController.open(it, opener) } }
            page<PlaylistRoute> { PlaylistPage(hiltViewModel(), opener::open) }
        }
    }
}
