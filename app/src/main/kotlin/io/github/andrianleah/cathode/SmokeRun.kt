package io.github.andrianleah.cathode

import android.content.Context
import android.util.Log
import io.github.andrianleah.cathode.core.engine.EngineFeeds
import io.github.andrianleah.cathode.core.engine.EnginePlayback
import io.github.andrianleah.cathode.core.engine.PlaybackState
import io.github.andrianleah.cathode.core.engine.PlaybackStatus
import io.github.andrianleah.cathode.core.model.Feeds
import io.github.andrianleah.cathode.core.model.VideoRow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.cancellation.CancellationException

/**
 * A check of the whole chain on a device, started by `MainActivity --ez smoke true` (scripts/smoke.sh): Home loads,
 * then a video plays past two seconds, then a second one plays in the same player screen. It reports to logcat under
 * [TAG]: `PASS <step> …`, `SKIP <step>: <reason>` or `FAIL <step>: <reason>`, then `DONE`. The same check runs on any
 * APK, shrunk or not.
 */
class SmokeRun(private val feeds: Feeds = EngineFeeds()) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val playback = MutableStateFlow<PlaybackState?>(null)
    private var job: Job? = null
    private var screensOpened = 0

    /** Each player screen says so when it is created. */
    fun playerScreenOpened() {
        screensOpened++
    }

    /** The player screen reports here. */
    fun publish(state: PlaybackState) {
        playback.value = state
    }

    fun start(context: Context) {
        if (job?.isActive == true) return
        job = scope.launch {
            checkHome()
            if (checkPlayback(context)) checkNext(context)
            Log.i(TAG, "DONE")
        }
    }

    private suspend fun checkHome() {
        val home = checkRows("home", feeds.home())
        // The service sometimes sends a visitor who is not signed in an empty Home (SmartTube's Home is empty then
        // too), so an empty Home cannot tell whether the engine still reads the service's rows: Live, which has rows
        // then, can.
        if (home?.isEmpty() == true) {
            Log.w(TAG, "SKIP home: the service sent an empty Home, as it sometimes does when not signed in")
            val live = checkRows("live", feeds.live())
            if (live?.isEmpty() == true) fail("live", "no rows either")
        }
    }

    /** Logs PASS when [feed] has rows, FAIL on an error or a timeout; returns its first rows, or null after a FAIL. */
    private suspend fun checkRows(step: String, feed: Flow<List<VideoRow>>): List<VideoRow>? = try {
        val rows = withTimeoutOrNull(HOME_TIMEOUT_MS) { feed.first() }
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

    /** Opens Big Buck Bunny from the start screen; true when it played. */
    private suspend fun checkPlayback(context: Context): Boolean {
        val video = TestVideos.BIG_BUCK_BUNNY
        playback.value = null
        EnginePlayback.open(context, video)
        return reportPlayed("playback", video, playsFor(video))
    }

    /** Opens Sintel while Big Buck Bunny plays: the engine must play it in the same player screen, not a new one. */
    private suspend fun checkNext(context: Context) {
        val video = TestVideos.SINTEL
        val screensBefore = screensOpened
        EnginePlayback.open(context, video)
        val played = playsFor(video)
        if (screensOpened != screensBefore) {
            fail("next", "a second player screen opened")
        } else {
            reportPlayed("next", video, played)
        }
    }

    /**
     * Waits until [video] has played [PLAYED_MS] from the first position it reports while playing (the engine resumes a
     * video where the last run left it, so not from zero); returns both positions, or null after the timeout.
     */
    private suspend fun playsFor(video: String): Pair<Long, Long>? = withTimeoutOrNull(PLAYBACK_TIMEOUT_MS) {
        val states = playback.filterNotNull().filter { it.videoId == video }
        val start = states.first { it.status == PlaybackStatus.Playing && it.positionMs > 0 }.positionMs
        start to states.first { it.positionMs >= start + PLAYED_MS }.positionMs
    }

    /** Logs PASS for [played], or FAIL with what the player screen last showed; true on PASS. */
    private fun reportPlayed(step: String, video: String, played: Pair<Long, Long>?): Boolean {
        val last = playback.value
        when {
            played != null -> Log.i(TAG, "PASS $step $video from=${played.first} at=${played.second}")
            last?.status == PlaybackStatus.Failed -> fail(step, "failed: ${last.title}")
            else -> fail(
                step,
                "after ${PLAYBACK_TIMEOUT_MS / 1000} s: ${last?.status ?: "no player screen"} at ${last?.positionMs ?: 0} ms",
            )
        }
        return played != null
    }

    private fun fail(step: String, reason: String) = Log.e(TAG, "FAIL $step: $reason")

    companion object {
        const val TAG = "CathodeSmoke"
        private const val HOME_TIMEOUT_MS = 30_000L
        private const val PLAYBACK_TIMEOUT_MS = 60_000L
        private const val PLAYED_MS = 2_000L
    }
}
