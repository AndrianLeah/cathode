package io.github.andrianleah.cathode

import android.content.Context
import android.util.Log
import io.github.andrianleah.cathode.core.engine.EnginePlayback
import io.github.andrianleah.cathode.core.engine.FeedRow
import io.github.andrianleah.cathode.core.engine.HomeFeed
import io.github.andrianleah.cathode.core.engine.PlaybackState
import io.github.andrianleah.cathode.core.engine.PlaybackStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.cancellation.CancellationException

/**
 * A check of the whole chain on a device, started by `MainActivity --ez smoke true` (scripts/smoke.sh): Home loads,
 * then a video plays past two seconds. It reports to logcat under [TAG]: `PASS <step> …`, `SKIP <step>: <reason>` or
 * `FAIL <step>: <reason>`, then `DONE`. The same check runs on any APK, shrunk or not.
 */
class SmokeRun {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val playback = MutableStateFlow<PlaybackState?>(null)
    private var job: Job? = null

    /** The player screen reports here. */
    fun publish(state: PlaybackState) {
        playback.value = state
    }

    fun start(context: Context) {
        if (job?.isActive == true) return
        job = scope.launch {
            checkHome()
            checkPlayback(context)
            Log.i(TAG, "DONE")
        }
    }

    private suspend fun checkHome() {
        val home = checkRows("home", HomeFeed())
        // The service sometimes sends a visitor who is not signed in an empty Home (SmartTube's Home is empty then
        // too), so an empty Home cannot tell whether the engine still reads the service's rows: Music, which has rows
        // then, can.
        if (home?.isEmpty() == true) {
            Log.w(TAG, "SKIP home: the service sent an empty Home, as it sometimes does when not signed in")
            val music = checkRows("music", HomeFeed.music())
            if (music?.isEmpty() == true) fail("music", "no rows either")
        }
    }

    /** Logs PASS when [feed] has rows, FAIL on an error or a timeout; returns its first rows, or null after a FAIL. */
    private suspend fun checkRows(step: String, feed: HomeFeed): List<FeedRow>? = try {
        val rows = withTimeoutOrNull(HOME_TIMEOUT_MS) { feed.rows().first() }
        when {
            rows == null -> fail(step, "no rows within ${HOME_TIMEOUT_MS / 1000} s")
            rows.isNotEmpty() -> Log.i(TAG, "PASS $step rows=${rows.size}")
        }
        rows
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        fail(step, e.toString())
        null
    }

    private suspend fun checkPlayback(context: Context) {
        val video = TestVideos.BIG_BUCK_BUNNY
        playback.value = null
        EnginePlayback.open(context, video)
        val states = playback.filterNotNull()
        val played = withTimeoutOrNull(PLAYBACK_TIMEOUT_MS) {
            // The engine resumes a video where the last run left it, so progress counts from the first position it
            // reports while playing, not from zero.
            val start = states.first { it.status == PlaybackStatus.Playing && it.positionMs > 0 }.positionMs
            start to states.first { it.positionMs >= start + PLAYED_MS }.positionMs
        }
        val last = playback.value
        when {
            played != null -> Log.i(TAG, "PASS playback $video from=${played.first} at=${played.second}")
            last?.status == PlaybackStatus.Failed -> fail("playback", "failed: ${last.title}")
            else -> fail(
                "playback",
                "after ${PLAYBACK_TIMEOUT_MS / 1000} s: ${last?.status ?: "no player screen"} at ${last?.positionMs ?: 0} ms",
            )
        }
    }

    private fun fail(step: String, reason: String) = Log.e(TAG, "FAIL $step: $reason")

    companion object {
        const val TAG = "CathodeSmoke"
        private const val HOME_TIMEOUT_MS = 30_000L
        private const val PLAYBACK_TIMEOUT_MS = 60_000L
        private const val PLAYED_MS = 2_000L
    }
}
