package io.github.andrianleah.cathode.feature.search

import android.content.Context
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.andrianleah.cathode.core.navigation.FeatureEntry
import io.github.andrianleah.cathode.core.navigation.RailEntry
import io.github.andrianleah.cathode.core.navigation.SearchKey
import io.github.andrianleah.cathode.core.navigation.SearchRoute
import io.github.andrianleah.cathode.core.model.VideoOpener
import io.github.andrianleah.cathode.core.navigation.open
import io.github.andrianleah.cathode.core.navigation.page
import io.github.andrianleah.cathode.core.designsystem.R as Icons

@Module
@InstallIn(SingletonComponent::class)
internal object SearchFeature {
    @Provides
    @IntoSet
    fun entry(opener: VideoOpener, @ApplicationContext context: Context, searchKey: SearchKey): FeatureEntry = object : FeatureEntry {
        override val railEntry = RailEntry(
            SearchRoute, R.string.search, Icons.drawable.symbol_search, Icons.drawable.symbol_search_filled, order = 1,
        )

        override fun NavGraphBuilder.register(navController: NavController) {
            val ear = AndroidEar(context)
            page<SearchRoute> { SearchPage(hiltViewModel(), ear, searchKey, onOpen = { navController.open(it, opener) }) }
        }
    }
}
