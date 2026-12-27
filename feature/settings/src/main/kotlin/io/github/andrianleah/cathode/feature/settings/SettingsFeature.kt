package io.github.andrianleah.cathode.feature.settings

import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.andrianleah.cathode.core.model.Accounts
import io.github.andrianleah.cathode.core.model.AppVersion
import io.github.andrianleah.cathode.core.model.Casting
import io.github.andrianleah.cathode.core.model.Reports
import io.github.andrianleah.cathode.core.model.Settings
import io.github.andrianleah.cathode.core.model.Updates
import io.github.andrianleah.cathode.core.navigation.AccountsCall
import io.github.andrianleah.cathode.core.navigation.FeatureEntry
import io.github.andrianleah.cathode.core.navigation.RailEntry
import io.github.andrianleah.cathode.core.navigation.ReportRoute
import io.github.andrianleah.cathode.core.navigation.SettingsRoute
import io.github.andrianleah.cathode.core.navigation.page
import kotlinx.serialization.Serializable
import io.github.andrianleah.cathode.core.designsystem.R as Icons

/** Which parts of a video are skipped by themselves. */
@Serializable
internal data object SkippingRoute

@Module
@InstallIn(SingletonComponent::class)
internal object SettingsFeature {
    @Provides
    @IntoSet
    fun entry(
        settings: Settings, accounts: Accounts, casting: Casting, updates: Updates, reports: Reports, version: AppVersion,
        accountsCall: AccountsCall,
    ): FeatureEntry =
        object : FeatureEntry {
            override val railEntry = RailEntry(
                SettingsRoute, R.string.settings_name, Icons.drawable.symbol_settings, Icons.drawable.symbol_settings_filled, order = 6,
            )

            override fun NavGraphBuilder.register(navController: NavController) {
                page<SettingsRoute> {
                    SettingsPage(
                        settings, accounts, casting, updates, reports, version,
                        onAccounts = dropUnlessResumed { accountsCall.call() },
                        onSkipping = dropUnlessResumed { navController.navigate(SkippingRoute) },
                        onReport = dropUnlessResumed { navController.navigate(ReportRoute) },
                    )
                }
                page<SkippingRoute> { SkippingPage(settings) }
            }
        }
}
