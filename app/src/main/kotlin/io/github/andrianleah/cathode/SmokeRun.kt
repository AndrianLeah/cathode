package io.github.andrianleah.cathode

import android.content.Context
import android.util.Log
import io.github.andrianleah.cathode.core.engine.EnginePlayback
import io.github.andrianleah.cathode.core.model.About
import io.github.andrianleah.cathode.core.model.Accounts
import io.github.andrianleah.cathode.core.model.AccountsState
import io.github.andrianleah.cathode.core.model.Channel
import io.github.andrianleah.cathode.core.model.Channels
import io.github.andrianleah.cathode.core.model.Feeds
import io.github.andrianleah.cathode.core.model.Lists
import io.github.andrianleah.cathode.core.model.Phase
import io.github.andrianleah.cathode.core.model.PlayerState
import io.github.andrianleah.cathode.core.model.Progress
import io.github.andrianleah.cathode.core.model.Search
import io.github.andrianleah.cathode.core.model.VideoRow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.cancellation.CancellationException

/**
 * A check of the whole chain on a device, started by `MainActivity --ez smoke true` (scripts/smoke.sh): Home loads,
 * then a video plays past two seconds, its comments, the replies to one and its description load, then a second video
 * plays in the same player screen, then the lists of whoever is signed in load or, with nobody signed in, what a search
 * finds and the page of a channel in it: of all that loads it says how much there is and nothing else. It reports to
 * logcat under [TAG]: `PASS <step> …`, `SKIP <step>: <reason>` or `FAIL <step>: <reason>`, then `DONE`. The same check
 * runs on any APK, shrunk or not.
 */
class SmokeRun(
    private val feeds: Feeds,
    private val accounts: Accounts,
    private val lists: Lists,
    private val search: Search,
    private val channels: Channels,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val playback = MutableStateFlow<Shown?>(null)

    /** Apart from [Shown], which a FAIL prints: what people write goes in no log. */
    private val about = MutableStateFlow<About?>(null)
    private var job: Job? = null
    private var screensOpened = 0

    /** Each player screen says so when it is created. */
    fun playerScreenOpened() {
        screensOpened++
    }

    /** The player screen reports here. */
    fun publish(state: PlayerState, progress: Progress) {
        playback.value = Shown(state.video?.id, state.phase, progress.positionMs)
        about.value = state.about
    }

    private data class Shown(val video: String?, val phase: Phase, val positionMs: Long)

    fun start(context: Context) {
        if (job?.isActive == true) return
        job = scope.launch {
            checkHome()
            if (checkPlayback(context)) {
                checkBeside()
                checkNext(context)
            }
            if (accounts.state.filterIsInstance<AccountsState.Known>().first().current == null) {
                Log.w(TAG, "SKIP lists: nobody is signed in")
                checkSearch()
            } else {
                checkLists()
                Log.w(TAG, "SKIP search: somebody is signed in")
            }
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

    /** Opens Big Buck Bunny over the first page; true when it played. */
    private suspend fun checkPlayback(context: Context): Boolean {
        val video = TestVideos.BIG_BUCK_BUNNY
        playback.value = null
        EnginePlayback.open(context, video)
        return reportPlayed("playback", video, playsFor(video))
    }

    /** What stands beside the video that plays: the first of its comments, the replies to one of them, its description. */
    private suspend fun checkBeside() = count("beside") {
        val known = about.filterNotNull().first { it.comments != null }
        val comments = checkNotNull(known.comments).load().items
        val replies = comments.firstNotNullOf { it.replies }.pages.load().items
        check(replies.isNotEmpty() && known.description.isNotEmpty())
        "comments=${comments.size} replies=${replies.size} description=${known.description.length}"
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

    /** The channels with the newest videos of all of them, and the library with the history. */
    private suspend fun checkLists() = count("lists") {
        val (channels, library) = listOf(lists.channels(), lists.library())
            .map { all -> all.size to lists.videos(all.first()).first().sumOf { it.cards.size } }
        "channels=${channels.first} newest=${channels.second} library=${library.first} history=${library.second}"
    }

    /** What a search finds as you type, and the page of the first channel in it. */
    private suspend fun checkSearch() = count("search") {
        val found = search.results("Blender Studio", quiet = true).first().flatMap { it.cards }
        val rows = channels.rows(found.filterIsInstance<Channel>().first()).first()
        "found=${found.size} suggestions=${search.suggestions("blender").size} channel=${rows.size}"
    }

    /** Logs PASS with what [counts] says, or FAIL on an error or a timeout. */
    private suspend fun count(step: String, counts: suspend () -> String) = try {
        when (val counted = withTimeoutOrNull(HOME_TIMEOUT_MS) { counts() }) {
            null -> fail(step, "not all within ${HOME_TIMEOUT_MS / 1000} s")
            else -> Log.i(TAG, "PASS $step $counted")
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        fail(step, e.javaClass.simpleName) // Its message could name something of the account's.
    }

    /**
     * Waits until [video] has played [PLAYED_MS] from the first position it reports while playing (the engine resumes a
     * video where the last run left it, so not from zero); returns both positions, or null after the timeout.
     */
    private suspend fun playsFor(video: String): Pair<Long, Long>? = withTimeoutOrNull(PLAYBACK_TIMEOUT_MS) {
        val states = playback.filterNotNull().filter { it.video == video }
        val start = states.first { it.phase == Phase.Playing && it.positionMs > 0 }.positionMs
        start to states.first { it.positionMs >= start + PLAYED_MS }.positionMs
    }

    /** Logs PASS for [played], or FAIL with what the player screen last showed; true on PASS. */
    private fun reportPlayed(step: String, video: String, played: Pair<Long, Long>?): Boolean {
        if (played != null) {
            Log.i(TAG, "PASS $step $video from=${played.first} at=${played.second}")
        } else {
            fail(step, "after ${PLAYBACK_TIMEOUT_MS / 1000} s: ${playback.value ?: "no player screen"}")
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
