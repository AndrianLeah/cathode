package io.github.andrianleah.cathode.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.andrianleah.cathode.core.navigation.AccountsCall
import io.github.andrianleah.cathode.core.navigation.ChannelCall
import io.github.andrianleah.cathode.core.navigation.SearchKey
import javax.inject.Singleton

/** What the shell hears from a page, or tells it. */
@Module
@InstallIn(SingletonComponent::class)
internal object ShellModule {
    @Provides
    @Singleton
    fun searchKey() = SearchKey()

    @Provides
    @Singleton
    fun channelCall() = ChannelCall()

    @Provides
    @Singleton
    fun accountsCall() = AccountsCall()
}
