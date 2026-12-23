package io.github.andrianleah.cathode.di

import android.app.Application
import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.andrianleah.cathode.core.engine.EngineAccounts
import io.github.andrianleah.cathode.core.engine.EngineChannels
import io.github.andrianleah.cathode.core.engine.EngineFeeds
import io.github.andrianleah.cathode.core.engine.EngineOpener
import io.github.andrianleah.cathode.core.engine.EngineSearch
import io.github.andrianleah.cathode.core.model.Accounts
import io.github.andrianleah.cathode.core.model.AppVersion
import io.github.andrianleah.cathode.core.model.Channels
import io.github.andrianleah.cathode.core.model.Connection
import io.github.andrianleah.cathode.core.model.Feeds
import io.github.andrianleah.cathode.core.model.Lists
import io.github.andrianleah.cathode.core.model.Search
import io.github.andrianleah.cathode.core.model.Settings
import io.github.andrianleah.cathode.core.model.VideoOpener
import javax.inject.Singleton

/** What the features ask for, given by the engine and by Android: the features know neither. */
@Module
@InstallIn(SingletonComponent::class)
internal object EngineModule {
    @Provides
    @Singleton
    fun engineAccounts(app: Application) = EngineAccounts(app)

    @Provides
    fun accounts(accounts: EngineAccounts): Accounts = accounts

    @Provides
    @Singleton
    fun engineFeeds(accounts: EngineAccounts) = EngineFeeds(accounts)

    @Provides
    fun feeds(feeds: EngineFeeds): Feeds = feeds

    @Provides
    fun lists(feeds: EngineFeeds): Lists = feeds

    @Provides
    @Singleton
    fun search(accounts: EngineAccounts): Search = EngineSearch(accounts)

    @Provides
    @Singleton
    fun channels(accounts: EngineAccounts): Channels = EngineChannels(accounts)

    @Provides
    @Singleton
    fun opener(@ApplicationContext context: Context): VideoOpener = EngineOpener(context)

    @Provides
    @Singleton
    fun connection(@ApplicationContext context: Context): Connection = AndroidConnection(context)

    @Provides
    @Singleton
    fun keptSettings(@ApplicationContext context: Context) = KeptSettings(context)

    @Provides
    fun settings(settings: KeptSettings): Settings = settings

    @Provides
    fun version(@ApplicationContext context: Context) =
        AppVersion(context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty())
}
