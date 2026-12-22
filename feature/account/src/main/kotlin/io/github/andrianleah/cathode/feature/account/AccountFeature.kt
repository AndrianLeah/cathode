package io.github.andrianleah.cathode.feature.account

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.andrianleah.cathode.core.designsystem.R as Icons
import io.github.andrianleah.cathode.core.navigation.AccountsRoute
import io.github.andrianleah.cathode.core.navigation.FeatureEntry
import io.github.andrianleah.cathode.core.navigation.RailEntry
import io.github.andrianleah.cathode.core.navigation.SignInRoute
import io.github.andrianleah.cathode.core.navigation.TakeFullScreen

@Module
@InstallIn(SingletonComponent::class)
internal object AccountFeature {
    @Provides
    @IntoSet
    fun entry(): FeatureEntry = object : FeatureEntry {
        // With somebody signed in the rail has their name and picture instead.
        override val railEntry = RailEntry(
            AccountsRoute, R.string.sign_in_name, Icons.drawable.symbol_person_add, Icons.drawable.symbol_person_add, order = 0,
        )

        override fun NavGraphBuilder.register(navController: NavController) {
            accountsPage(navController)
            signInPage(navController) { hiltViewModel() }
        }
    }
}

private fun NavGraphBuilder.accountsPage(navController: NavController) = composable<AccountsRoute> {
    val back = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    AccountsPage(
        hiltViewModel(),
        onAdd = dropUnlessResumed { navController.navigate(SignInRoute) },
        onClose = dropUnlessResumed { back?.onBackPressed() }, // To Home: a page does not know the way, but Back does.
    )
}

/** Sign in, over the page that opened it, which comes back when it is over. */
internal fun NavGraphBuilder.signInPage(navController: NavController, model: @Composable () -> SignInViewModel) =
    composable<SignInRoute> {
        TakeFullScreen()
        val signIn = model()
        val state by signIn.state.collectAsStateWithLifecycle()
        // By its name, so that a second press as it goes away does not close the page before as well.
        SignInPage(state, signIn::ask, onLeave = { navController.popBackStack<SignInRoute>(inclusive = true) })
    }
