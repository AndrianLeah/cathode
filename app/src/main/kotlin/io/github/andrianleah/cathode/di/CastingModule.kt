package io.github.andrianleah.cathode.di

import android.app.Application
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.andrianleah.cathode.core.engine.EngineCasting
import io.github.andrianleah.cathode.core.model.Casting
import kotlinx.coroutines.MainScope
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal object CastingModule {
    @Provides
    @Singleton
    fun engineCasting(app: Application) = EngineCasting(app, MainScope())

    @Provides
    fun casting(casting: EngineCasting): Casting = casting
}
