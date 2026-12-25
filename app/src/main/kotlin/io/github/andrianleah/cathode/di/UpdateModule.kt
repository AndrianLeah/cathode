package io.github.andrianleah.cathode.di

import android.content.Context
import android.os.Build
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.andrianleah.cathode.MainActivity
import io.github.andrianleah.cathode.core.model.Updates
import io.github.andrianleah.cathode.core.update.ApkDownloader
import io.github.andrianleah.cathode.core.update.GitHubReleases
import io.github.andrianleah.cathode.core.update.GitHubUpdates
import io.github.andrianleah.cathode.core.update.UpdateInstaller
import io.github.andrianleah.cathode.core.update.UrlHttp
import io.github.andrianleah.cathode.core.update.Version
import java.io.File
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope

/** The version name of the APK that runs: "1.0.0" from a release's tag v1.0.0, "0.1.0-dev" when no tag gave it one. */
internal fun installedVersionName(context: Context): String =
    context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()

/** Newer versions: the project's latest release against the version this APK was built as. */
@Module
@InstallIn(SingletonComponent::class)
internal object UpdateModule {
    @Provides
    @Singleton
    fun updates(@ApplicationContext context: Context): Updates {
        val name = installedVersionName(context)
        val http = UrlHttp()
        return GitHubUpdates(
            releases = GitHubReleases(http, name, Build.SUPPORTED_ABIS.toList()),
            // In the cache: Android may take it back, and each start deletes what an earlier run left.
            downloader = ApkDownloader(http, File(context.cacheDir, "update")),
            installer = UpdateInstaller(context) { it is MainActivity },
            // Null for a build of one's own, whose name is no version (app/build.gradle.kts). No release installs
            // over that, whose key is another: it would be offered every day, in vain, and over the pages that the
            // scripts look at.
            installed = Version.parse(name),
            kept = context.getSharedPreferences("updates", Context.MODE_PRIVATE),
            scope = MainScope(),
            clock = System::currentTimeMillis,
            io = Dispatchers.IO,
        )
    }
}
