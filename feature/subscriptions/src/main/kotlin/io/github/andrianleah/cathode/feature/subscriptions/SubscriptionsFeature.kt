package io.github.andrianleah.cathode.feature.subscriptions

import android.content.Context
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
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
internal object SubscriptionsFeature {
    @Provides
    @IntoSet
    fun entry(opener: VideoOpener): FeatureEntry = object : FeatureEntry {
        override val railEntry = RailEntry(
            SubscriptionsRoute, R.string.subscriptions_name, Icons.drawable.symbol_subscriptions,
            Icons.drawable.symbol_subscriptions_filled, order = 3,
        )

        override fun NavGraphBuilder.register(navController: NavController) {
            page<SubscriptionsRoute> {
                SubscriptionsPage(
                    hiltViewModel(), opener::open, onSignIn = dropUnlessResumed { navController.navigate(SignInRoute) },
                )
            }
        }
    }

    @Provides
    fun visits(@ApplicationContext context: Context): Visits = Visits(context, System::currentTimeMillis)
}

@Serializable
internal data object SubscriptionsRoute
