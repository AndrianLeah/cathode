package io.github.andrianleah.cathode.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.andrianleah.cathode.core.model.Casting
import io.github.andrianleah.cathode.core.model.Linking
import io.github.andrianleah.cathode.core.model.UpdateState
import io.github.andrianleah.cathode.core.model.Updates
import io.github.andrianleah.cathode.core.model.WakePermission
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow

/**
 * What Settings asks for and two other branches build, so that this one builds alone: no code ever comes, this TV cannot
 * be woken and no look has an answer. The merge deletes this file, and binds the real ones.
 */
@Module
@InstallIn(SingletonComponent::class)
internal object NotYetModule {
    @Provides
    fun casting(): Casting = object : Casting {
        override val linked = MutableStateFlow(false)
        override val wakes = MutableStateFlow(false)
        override fun link(): Flow<Linking> = flow { error("not built yet") }
        override fun setLinked() = Unit
        override suspend fun unlink() = Unit
        override fun setWakes(on: Boolean) = Unit
        override fun permission() = WakePermission.Unavailable
        override fun openSettings() = Unit
    }

    @Provides
    fun updates(): Updates = object : Updates {
        override val state = MutableStateFlow<UpdateState>(UpdateState.Unknown)
        override suspend fun look(asked: Boolean) {
            state.value = UpdateState.NoAnswer
        }

        override fun update() = Unit
        override fun later() = Unit
        override fun openSettings() = Unit
    }
}
