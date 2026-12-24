package io.github.andrianleah.cathode.core.update

import android.content.SharedPreferences
import android.util.Log
import io.github.andrianleah.cathode.core.model.NewVersion
import io.github.andrianleah.cathode.core.model.UpdateState
import io.github.andrianleah.cathode.core.model.Updates
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val HOUR = 60 * 60 * 1_000L
private const val DAY = 24 * HOUR
private const val LOOKED = "looked"
private const val LATER = "later"

/**
 * The one keeper of what is known about newer versions. It lives as long as the app, in [scope], so a download goes on
 * when the page changes. Call it on [scope]'s thread, the main one; what blocks runs on [io]. [kept] holds when it
 * last looked and when "Later" was said. [installed] is null for a build whose version is none: it is offered nothing.
 */
class GitHubUpdates(
    private val releases: ReleaseSource,
    private val downloader: ReleaseDownloader,
    private val installer: ApkInstaller,
    private val installed: Version?,
    private val kept: SharedPreferences,
    private val scope: CoroutineScope,
    private val clock: () -> Long,
    private val io: CoroutineDispatcher,
) : Updates {
    private val states = MutableStateFlow<UpdateState>(UpdateState.Unknown)
    override val state: StateFlow<UpdateState> = states.asStateFlow()

    /** The release of the offer in [states]. */
    private var release: Release? = null
    private var looking: Job? = null
    private var working: Job? = null
    private val cleaned = scope.launch(io) { downloader.clean() }

    init {
        scope.launch { installer.outcomes.collect(::ended) }
        // Allowed in the TV's settings, and back from them.
        scope.launch {
            installer.returns.collect {
                if (states.value is UpdateState.NotAllowed && installer.canInstall()) update()
            }
        }
    }

    override suspend fun look(asked: Boolean) {
        (looking?.takeIf { it.isActive } ?: startLook(asked))?.join()
    }

    private fun startLook(asked: Boolean): Job? {
        val before = states.value
        if (before is UpdateState.Downloading || before is UpdateState.Installing) return null
        if (!asked && (withinADayOf(LOOKED) || withinADayOf(LATER))) return null
        kept.edit().putLong(LOOKED, clock()).apply()
        // The day's look behind an offer says nothing of itself: the offer stays until there is another answer.
        val silent = !asked && before is UpdateState.Offer
        if (!silent) states.value = UpdateState.Looking
        return scope.launch {
            try {
                val newer = installed?.let { mine -> withContext(io) { releases.latest() }?.takeIf { it.version > mine } }
                release = newer
                states.value = newer?.let { UpdateState.Ready(it.offered()) } ?: UpdateState.UpToDate
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(UPDATE_LOG, "no answer about releases: ${e.javaClass.simpleName}")
                // A TV just turned on may have no network yet: the day's look is due again in an hour.
                kept.edit().putLong(LOOKED, clock() - DAY + HOUR).apply()
                if (!silent) states.value = UpdateState.NoAnswer
            }
        }.also { looking = it }
    }

    override fun update() {
        val version = (states.value as? UpdateState.Offer)?.version ?: return
        val release = release ?: return
        if (working?.isActive == true) return
        looking?.cancel()
        if (!installer.canInstall()) {
            states.value = UpdateState.NotAllowed(version)
            return
        }
        // One that "Later" stopped may still be letting go of its file, which has the same name.
        val previous = working
        states.value = UpdateState.Downloading(version, 0, release.size)
        working = scope.launch {
            previous?.join()
            cleaned.join()
            try {
                downloader.download(release).flowOn(io).collect { step ->
                    when (step) {
                        is Download.Progress -> states.value = UpdateState.Downloading(version, step.bytes, release.size)
                        Download.Failed -> states.value = UpdateState.Failed(version)
                        is Download.Done -> {
                            states.value = UpdateState.Installing(version)
                            if (!withContext(io) { installer.install(step.file) }) states.value = UpdateState.Failed(version)
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(UPDATE_LOG, "update failed: ${e.javaClass.simpleName}")
                states.value = UpdateState.Failed(version)
            }
        }
    }

    override fun later() {
        if (states.value !is UpdateState.Offer) return
        looking?.cancel()
        working?.cancel()
        kept.edit().putLong(LATER, clock()).apply()
        states.value = UpdateState.Unknown
    }

    override fun openSettings() = installer.openSettings()

    private fun ended(outcome: InstallOutcome) {
        val version = (states.value as? UpdateState.Installing)?.version ?: return
        states.value = when (outcome) {
            InstallOutcome.Cancelled -> UpdateState.Ready(version)
            InstallOutcome.Failed -> UpdateState.Failed(version)
        }
    }

    /** A clock that was set back counts as a day gone by. */
    private fun withinADayOf(key: String) = kept.contains(key) && clock() - kept.getLong(key, 0) in 0 until DAY

    private fun Release.offered() = NewVersion(version.shown, changes)
}
