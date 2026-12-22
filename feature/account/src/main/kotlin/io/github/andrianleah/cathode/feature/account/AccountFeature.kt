package io.github.andrianleah.cathode.feature.account

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.andrianleah.cathode.core.navigation.FeatureEntry
import io.github.andrianleah.cathode.core.navigation.SignInRoute

@Module
@InstallIn(SingletonComponent::class)
internal object AccountFeature {
    @Provides
    @IntoSet
    fun entry(): FeatureEntry = object : FeatureEntry {
        override val fullScreen = setOf(SignInRoute::class)

        override fun NavGraphBuilder.register(navController: NavController) {
            signInPage(navController) { hiltViewModel() }
        }
    }
}

/** Sign in, over the page that opened it, which comes back when it is over. */
internal fun NavGraphBuilder.signInPage(navController: NavController, model: @Composable () -> SignInViewModel) =
    composable<SignInRoute> {
        val signIn = model()
        val state by signIn.state.collectAsStateWithLifecycle()
        // By its name, so that a second press as it goes away does not close the page before as well.
        SignInPage(state, signIn::ask, onLeave = { navController.popBackStack<SignInRoute>(inclusive = true) })
    }
