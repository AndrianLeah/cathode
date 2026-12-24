package io.github.andrianleah.cathode.core.update

import android.content.SharedPreferences
import android.util.Log
import io.github.andrianleah.cathode.core.model.NewVersion
import io.github.andrianleah.cathode.core.model.UpdateState
import io.github.andrianleah.cathode.core.model.Updates
import java.io.File
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val HOUR = 60 * 60 * 1_000L
private const val DAY = 24 * HOUR

/** How long after finding no permission an update is still wanted: Android may kill the app as it is given. */
private const val WANTED_FOR = 10 * 60 * 1_000L

/** How long an install with no word from Android, after its question, still counts as running. */
private const val ANSWER_MS = 20 * 1_000L
private const val LOOKED = "looked"
private const val LATER = "later"
private const val WANTED = "wanted"
private const val FOUND = "found"

/**
 * The one keeper of what is known about newer versions. It lives as long as the app, in [scope], so a download goes on
 * when the page changes. Call it on [scope]'s thread, the main one; what blocks runs on [io]. [kept] holds when it
 * last looked and what it found, when "Later" was said, and when an update was wanted but not allowed. [installed] is
 * null for a build that is no release: it is offered nothing.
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
    private var lookFailed = false

    /** The APK of the install under way, its session, and whether that has its compile profile. */
    private var apk: File? = null

    @Volatile private var session: Int? = null

    @Volatile private var profiled = false

    /** Whether Android's question is open, or was. */
    private var questioned = false
    private var unanswered: Job? = null
    private val cleaned = scope.launch(io) { downloader.clean() }

    init {
        scope.launch { installer.events.collect(::heard) }
        scope.launch { installer.inFront.collect { if (it) cameBack() } }
    }

    override suspend fun look(asked: Boolean) {
        (looking?.takeIf { it.isActive } ?: startLook(asked))?.join()
    }

    private fun startLook(asked: Boolean): Job? {
        val before = states.value
        if (before is UpdateState.Downloading || before is UpdateState.Installing) return null
        // Allowed in the settings, and killed by Android for it: what was wanted goes on in this run.
        val wanted = !asked && within(WANTED, WANTED_FOR) && installer.canInstall()
        // An offer found by an earlier run and not answered is due again, past the day's look but not past "Later".
        val forgotten = release == null && !lookFailed && newerThanInstalled(kept.getString(FOUND, null))
        if (!asked && !wanted && (within(LATER, DAY) || !forgotten && within(LOOKED, DAY))) return null
        kept.edit().putLong(LOOKED, clock()).apply()
        // The day's look behind an offer says nothing of itself: the offer stays until there is another answer.
        val silent = !asked && before is UpdateState.Offer
        if (!silent) states.value = UpdateState.Looking
        return scope.launch {
            try {
                val newer = installed?.let { mine -> withContext(io) { releases.latest() }?.takeIf { it.version > mine } }
                release = newer
                lookFailed = false
                kept.edit().putString(FOUND, newer?.version?.toString()).apply()
                states.value = newer?.let { UpdateState.Ready(it.offered()) } ?: UpdateState.UpToDate
                if (wanted) {
                    kept.edit().remove(WANTED).apply()
                    update()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(UPDATE_LOG, "no answer about releases: ${e.javaClass.simpleName}")
                // A TV just turned on may have no network yet: the day's look is due again in an hour.
                kept.edit().putLong(LOOKED, clock() - DAY + HOUR).apply()
                lookFailed = true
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
            kept.edit().putLong(WANTED, clock()).apply()
            states.value = UpdateState.NotAllowed(version)
            return
        }
        kept.edit().remove(WANTED).apply()
        forget()
        // One that "Later" stopped may still be letting go of its file, which has the same name.
        val previous = working
        states.value = UpdateState.Downloading(version, 0, release.size)
        working = scope.launch {
            previous?.join()
            cleaned.join()
            orFailed(version) {
                downloader.download(release).flowOn(io).collect { step ->
                    when (step) {
                        is Download.Progress -> states.value = UpdateState.Downloading(version, step.bytes, release.size)
                        Download.Failed -> states.value = UpdateState.Failed(version)
                        is Download.Done -> {
                            states.value = UpdateState.Installing(version)
                            apk = step.file
                            give(version, step.file, withProfile = true)
                        }
                    }
                }
            }
        }
    }

    private suspend fun orFailed(version: NewVersion, work: suspend () -> Unit) {
        try {
            work()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(UPDATE_LOG, "update failed: ${e.javaClass.simpleName}")
            forget()
            states.value = UpdateState.Failed(version)
        }
    }

    /** Hands [file] to Android. A session without the profile has all it needs, so the file can go. */
    private suspend fun give(version: NewVersion, file: File, withProfile: Boolean) {
        session = null
        var needed = false
        val taken = withContext(io) {
            installer.install(file, withProfile) { id, hasProfile ->
                session = id
                profiled = hasProfile
                needed = hasProfile
            }
        }
        if (!taken) states.value = UpdateState.Failed(version)
        if (!taken || !needed) file.delete()
    }

    private fun heard(event: InstallEvent) {
        val installing = states.value as? UpdateState.Installing
        val current = installing != null && event.session == session
        when (event) {
            is InstallEvent.Question -> when {
                // Given up with "Later", or an older try's.
                !current -> installer.abandon(event.session)
                // Home during the download, or a video: it would open over another app or over that, or not at all.
                !installer.inFront.value -> {
                    installer.abandon(event.session)
                    end(UpdateState.Ready(installing.version))
                }
                else -> {
                    unanswered?.cancel()
                    questioned = true
                    if (!event.open()) end(UpdateState.Failed(installing.version))
                }
            }
            is InstallEvent.Cancelled -> if (current) end(UpdateState.Ready(installing.version))
            is InstallEvent.Failed -> if (current) {
                val file = apk
                if (profiled && file != null) {
                    withoutProfile(installing.version, file)
                } else {
                    end(UpdateState.Failed(installing.version))
                }
            }
        }
    }

    /** Android may have refused the profile: once more with the APK alone. */
    private fun withoutProfile(version: NewVersion, file: File) {
        unanswered?.cancel()
        questioned = false
        profiled = false
        val previous = working
        working = scope.launch {
            previous?.join()
            orFailed(version) { give(version, file, withProfile = false) }
        }
    }

    /** A screen of the app is in front again. */
    private fun cameBack() {
        when (val now = states.value) {
            // Back from the TV's settings, where it was allowed.
            is UpdateState.NotAllowed -> if (installer.canInstall()) update()
            // Android says nothing when its question is left with Home; an accepted one also comes by here.
            is UpdateState.Installing -> if (questioned) {
                unanswered?.cancel()
                unanswered = scope.launch {
                    delay(ANSWER_MS)
                    if (states.value is UpdateState.Installing) end(UpdateState.Ready(now.version))
                }
            }
            else -> Unit
        }
    }

    private fun end(state: UpdateState) {
        states.value = state
        forget()
    }

    /** Lets go of the install under way: nothing of it is waited for, and its file goes. */
    private fun forget() {
        unanswered?.cancel()
        questioned = false
        session = null
        apk?.delete()
        apk = null
    }

    override fun later() {
        if (states.value !is UpdateState.Offer) return
        looking?.cancel()
        working?.cancel()
        kept.edit().putLong(LATER, clock()).remove(WANTED).apply()
        end(UpdateState.Unknown)
    }

    override fun openSettings() = installer.openSettings()

    /** A clock that was set back counts as the time gone by. */
    private fun within(key: String, time: Long) = kept.contains(key) && clock() - kept.getLong(key, 0) in 0 until time

    private fun newerThanInstalled(found: String?): Boolean {
        val version = found?.let(Version::parse) ?: return false
        return installed != null && version > installed
    }

    private fun Release.offered() = NewVersion(version.shown, changes)
}
