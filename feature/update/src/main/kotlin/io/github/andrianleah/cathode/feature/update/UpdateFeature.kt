package io.github.andrianleah.cathode.feature.update

import androidx.compose.runtime.Composable
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.andrianleah.cathode.core.model.AppVersion
import io.github.andrianleah.cathode.core.model.Updates
import io.github.andrianleah.cathode.core.navigation.FeatureEntry

@Module
@InstallIn(SingletonComponent::class)
internal object UpdateFeature {
    @Provides
    @IntoSet
    fun entry(updates: Updates, version: AppVersion): FeatureEntry = object : FeatureEntry {
        @Composable
        override fun Over() = UpdateQuestion(updates, version)
    }
}
