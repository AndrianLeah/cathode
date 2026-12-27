package io.github.andrianleah.cathode.feature.report

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.andrianleah.cathode.core.model.Reports
import io.github.andrianleah.cathode.core.navigation.FeatureEntry
import io.github.andrianleah.cathode.core.navigation.ReportRoute
import io.github.andrianleah.cathode.core.navigation.TakeFullScreen
import io.github.andrianleah.cathode.core.navigation.page

@Module
@InstallIn(SingletonComponent::class)
internal object ReportFeature {
    @Provides
    @IntoSet
    fun entry(reports: Reports): FeatureEntry = object : FeatureEntry {
        override fun NavGraphBuilder.register(navController: NavController) {
            page<ReportRoute> {
                TakeFullScreen()
                // By its name, so that a second press as it goes away does not close Settings as well.
                FromSettings(reports, onLeave = { navController.popBackStack<ReportRoute>(inclusive = true) })
            }
        }
    }
}
