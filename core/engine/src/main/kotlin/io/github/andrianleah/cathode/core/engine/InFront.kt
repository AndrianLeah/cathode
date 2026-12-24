package io.github.andrianleah.cathode.core.engine

import android.app.Activity
import android.app.Application
import android.os.Bundle
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlin.time.Duration.Companion.seconds

/** Whether the TV shows Cathode. */
internal class InFront(app: Application) : Application.ActivityLifecycleCallbacks {
    private val started = MutableStateFlow(0)

    /**
     * True for a moment more after Cathode has left: an activity that Android makes again has not left, and a phone is
     * still told that the video has stopped.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val now: Flow<Boolean> = flow {
        var told = false
        emitAll(
            started.map { it > 0 }.transformLatest { on ->
                if (told && !on) delay(LEAVING)
                told = on
                emit(on)
            }.distinctUntilChanged(),
        )
    }

    init {
        app.registerActivityLifecycleCallbacks(this)
    }

    override fun onActivityStarted(activity: Activity) = started.update { it + 1 }
    override fun onActivityStopped(activity: Activity) = started.update { it - 1 }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivityResumed(activity: Activity) = Unit
    override fun onActivityPaused(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
    override fun onActivityDestroyed(activity: Activity) = Unit

    private companion object {
        val LEAVING = 3.seconds
    }
}
