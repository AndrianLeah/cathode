package io.github.andrianleah.cathode.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.andrianleah.cathode.CathodeApp
import io.github.andrianleah.cathode.core.model.Reports
import io.github.andrianleah.cathode.core.report.reportsOf
import javax.inject.Singleton

/** Reports of crashes, of which the app itself has written down what it could since before Hilt was there. */
@Module
@InstallIn(SingletonComponent::class)
internal object ReportModule {
    @Provides
    @Singleton
    fun reports(@ApplicationContext context: Context): Reports =
        reportsOf(context, (context as CathodeApp).run, installedVersionName(context))
}
