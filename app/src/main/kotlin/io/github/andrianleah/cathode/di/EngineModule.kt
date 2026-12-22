package io.github.andrianleah.cathode.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.andrianleah.cathode.core.engine.EngineFeeds
import io.github.andrianleah.cathode.core.engine.EngineOpener
import io.github.andrianleah.cathode.core.model.Connection
import io.github.andrianleah.cathode.core.model.Feeds
import io.github.andrianleah.cathode.core.model.VideoOpener
import javax.inject.Singleton

/** What the features ask for, given by the engine and by Android: the features know neither. */
@Module
@InstallIn(SingletonComponent::class)
internal object EngineModule {
    @Provides
    @Singleton
    fun feeds(): Feeds = EngineFeeds()

    @Provides
    @Singleton
    fun opener(@ApplicationContext context: Context): VideoOpener = EngineOpener(context)

    @Provides
    @Singleton
    fun connection(@ApplicationContext context: Context): Connection = AndroidConnection(context)
}
