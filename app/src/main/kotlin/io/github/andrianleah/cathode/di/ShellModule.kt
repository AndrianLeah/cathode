package io.github.andrianleah.cathode.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.andrianleah.cathode.core.navigation.SearchKey
import javax.inject.Singleton

/** What the shell and a page tell each other. */
@Module
@InstallIn(SingletonComponent::class)
internal object ShellModule {
    @Provides
    @Singleton
    fun searchKey() = SearchKey()
}
