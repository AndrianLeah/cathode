package io.github.andrianleah.cathode.core.update

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.andrianleah.cathode.core.model.NewVersion
import io.github.andrianleah.cathode.core.model.UpdateState
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private const val HOUR = 60 * 60 * 1_000L
private const val DAY = 24 * HOUR

@RunWith(RobolectricTestRunner::class)
@OptIn(ExperimentalCoroutinesApi::class)
class GitHubUpdatesTest {
    private val context: Application = ApplicationProvider.getApplicationContext()
    private val kept = context.getSharedPreferences("updates", Context.MODE_PRIVATE)
    private var now = 10 * DAY

    private val newer = Release(Version(1, 1, 0), listOf("A change"), "https://example.test/a.apk", 1_000, null)
    private val offered = NewVersion("1.1", listOf("A change"))

    /** What the releases answer, or the error they give. */
    private var latest: Release? = newer
    private var error: Exception? = null
    private var asked = 0
    private val releases = ReleaseSource {
        asked++
        error?.let { throw it }
        latest
    }

    private val downloader = object : ReleaseDownloader {
        var downloads = 0
        var cleans = 0
        var end = CompletableDeferred<Download>()
        override fun download(release: Release) = flow {
            downloads++
            emit(Download.Progress(500))
            emit(end.await())
        }

        override fun clean() {
            cleans++
        }
    }

    private val installer = object : ApkInstaller {
        override val outcomes = MutableSharedFlow<InstallOutcome>()
        override val returns = MutableSharedFlow<Unit>()
        var allowed = true
        var takes = true
        var installed = mutableListOf<File>()
        var settingsOpened = 0
        override fun canInstall() = allowed
        override fun install(apk: File) = takes.also { installed += apk }
        override fun openSettings() {
            settingsOpened++
        }
    }

    private fun TestScope.updates(installed: Version? = Version(1, 0, 0)) = GitHubUpdates(
        releases, downloader, installer, installed, kept, backgroundScope, { now }, StandardTestDispatcher(testScheduler),
    ).also { runCurrent() }

    private fun TestScope.look(updates: GitHubUpdates, asked: Boolean = false) {
        backgroundScope.launch { updates.look(asked) }
        runCurrent()
    }

    private fun TestScope.offered(): GitHubUpdates = updates().also { look(it) }

    private fun TestScope.installing(): GitHubUpdates = offered().also {
        it.update()
        downloader.end.complete(Download.Done(File("a.apk")))
        runCurrent()
    }

    private fun TestScope.say(outcome: InstallOutcome) {
        backgroundScope.launch { installer.outcomes.emit(outcome) }
        runCurrent()
    }

    private fun TestScope.comeBack() {
        backgroundScope.launch { installer.returns.emit(Unit) }
        runCurrent()
    }

    @Test
    fun whatAnEarlierRunLeftGoesAtTheStart() = runTest {
        updates()
        assertEquals(1, downloader.cleans)
    }

    @Test
    fun aLookShowsThatItLooksThenWhatItFound() = runTest {
        val updates = updates()
        assertEquals(UpdateState.Unknown, updates.state.value)
        var seen: UpdateState? = null
        latest = newer
        backgroundScope.launch { updates.look(false) }
        backgroundScope.launch { seen = updates.state.value }
        runCurrent()
        assertEquals(UpdateState.Looking, seen)
        assertEquals(UpdateState.Ready(offered), updates.state.value)
    }

    @Test
    fun theSameOrAnOlderReleaseIsNoOffer() = runTest {
        val updates = updates(Version(1, 1, 0))
        look(updates)
        assertEquals(UpdateState.UpToDate, updates.state.value)
        latest = newer.copy(version = Version(1, 0, 9))
        look(updates, asked = true)
        assertEquals(UpdateState.UpToDate, updates.state.value)
    }

    @Test
    fun aBuildWhoseVersionIsNoneIsOfferedNothing() = runTest {
        val updates = updates(installed = null)
        look(updates, asked = true)
        assertEquals(UpdateState.UpToDate, updates.state.value)
        assertEquals(0, asked)
    }

    @Test
    fun nothingPublishedIsUpToDateAndNoAnswerIsSaid() = runTest {
        latest = null
        val updates = updates()
        look(updates)
        assertEquals(UpdateState.UpToDate, updates.state.value)
        error = IOException("offline")
        look(updates, asked = true)
        assertEquals(UpdateState.NoAnswer, updates.state.value)
    }

    @Test
    fun oneLookADayUnlessAsked() = runTest {
        latest = null
        val updates = updates()
        look(updates)
        now += DAY - 1
        look(updates)
        assertEquals(1, asked)
        look(updates, asked = true)
        assertEquals(2, asked)
        now += DAY
        look(updates)
        assertEquals(3, asked)
    }

    @Test
    fun aLookWithNoAnswerIsTriedAgainInAnHour() = runTest {
        error = IOException("the TV's network is not up yet")
        look(updates())
        now += HOUR - 1
        look(updates())
        assertEquals(1, asked)

        error = null
        now += 1
        val updates = updates()
        look(updates)
        assertEquals(2, asked)
        assertEquals(UpdateState.Ready(offered), updates.state.value)

        now += HOUR
        look(updates)
        assertEquals("an answer is the day's", 2, asked)
    }

    @Test
    fun theDayOfTheLastLookIsKept() = runTest {
        look(updates())
        look(updates())
        assertEquals(1, asked)
    }

    @Test
    fun aClockSetBackDoesNotStopTheLooks() = runTest {
        look(updates())
        now -= 5 * DAY
        look(updates())
        assertEquals(2, asked)
    }

    @Test
    fun twoLooksAtOnceAskOnce() = runTest {
        val updates = updates()
        backgroundScope.launch { updates.look(true) }
        backgroundScope.launch { updates.look(true) }
        runCurrent()
        assertEquals(1, asked)
    }

    @Test
    fun aDaysLookThatGetsNoAnswerKeepsTheOffer() = runTest {
        val updates = offered()
        now += DAY
        error = IOException("offline")
        look(updates)
        assertEquals(2, asked)
        assertEquals(UpdateState.Ready(offered), updates.state.value)
    }

    @Test
    fun laterKeepsItAwayForADayFromThen() = runTest {
        val updates = offered()
        now += DAY / 2
        updates.later()
        assertEquals(UpdateState.Unknown, updates.state.value)
        // A day after the look, but not after "Later", also in the next run.
        now += DAY / 2
        val next = updates()
        look(next)
        assertEquals(UpdateState.Unknown, next.state.value)
        assertEquals(1, asked)
        now += DAY / 2
        look(next)
        assertEquals(UpdateState.Ready(offered), next.state.value)
    }

    @Test
    fun askedByHandItIsOfferedDespiteLater() = runTest {
        val updates = offered()
        updates.later()
        look(updates, asked = true)
        assertEquals(UpdateState.Ready(offered), updates.state.value)
    }

    @Test
    fun updateDownloadsAndHandsItToAndroid() = runTest {
        val updates = offered()
        updates.update()
        assertEquals(UpdateState.Downloading(offered, 0, 1_000), updates.state.value)
        runCurrent()
        assertEquals(UpdateState.Downloading(offered, 500, 1_000), updates.state.value)
        updates.update()
        downloader.end.complete(Download.Done(File("a.apk")))
        runCurrent()
        assertEquals(1, downloader.downloads)
        assertEquals(listOf(File("a.apk")), installer.installed)
        assertEquals(UpdateState.Installing(offered), updates.state.value)
    }

    @Test
    fun updateWithoutAnOfferDoesNothing() = runTest {
        val updates = updates()
        updates.update()
        updates.later()
        runCurrent()
        assertEquals(UpdateState.Unknown, updates.state.value)
        assertEquals(0, downloader.downloads)
        look(updates)
        assertEquals(1, asked)
    }

    @Test
    fun aFailedDownloadCanBeTriedAgain() = runTest {
        val updates = offered()
        updates.update()
        downloader.end.complete(Download.Failed)
        runCurrent()
        assertEquals(UpdateState.Failed(offered), updates.state.value)
        downloader.end = CompletableDeferred()
        updates.update()
        runCurrent()
        assertEquals(UpdateState.Downloading(offered, 500, 1_000), updates.state.value)
        assertEquals(2, downloader.downloads)
    }

    @Test
    fun anApkAndroidDoesNotTakeIsAFailure() = runTest {
        installer.takes = false
        assertEquals(UpdateState.Failed(offered), installing().state.value)
    }

    @Test
    fun cancelInAndroidsQuestionGoesBackToTheOffer() = runTest {
        val updates = installing()
        say(InstallOutcome.Cancelled)
        assertEquals(UpdateState.Ready(offered), updates.state.value)
    }

    @Test
    fun anInstallThatFailsIsSaid() = runTest {
        val updates = installing()
        say(InstallOutcome.Failed)
        assertEquals(UpdateState.Failed(offered), updates.state.value)
    }

    /** Home instead of an answer leaves no word from Android: OK again starts over. */
    @Test
    fun aQuestionLeftUnansweredCanBeAskedAgain() = runTest {
        val updates = installing()
        updates.update()
        runCurrent()
        assertEquals(2, downloader.downloads)
    }

    @Test
    fun noLookWhileAnOfferIsOnItsWay() = runTest {
        val updates = offered()
        updates.update()
        look(updates, asked = true)
        downloader.end.complete(Download.Done(File("a.apk")))
        runCurrent()
        look(updates, asked = true)
        assertEquals(1, asked)
        assertEquals(UpdateState.Installing(offered), updates.state.value)
    }

    @Test
    fun laterStopsTheDownloadAndItCanStartAgain() = runTest {
        val updates = offered()
        updates.update()
        runCurrent()
        updates.later()
        downloader.end.complete(Download.Done(File("a.apk")))
        runCurrent()
        assertEquals(UpdateState.Unknown, updates.state.value)
        assertEquals(emptyList<File>(), installer.installed)
        look(updates, asked = true)
        updates.update()
        runCurrent()
        assertEquals(2, downloader.downloads)
        assertEquals(UpdateState.Installing(offered), updates.state.value)
    }

    @Test
    fun notAllowedIsSaidAndNothingIsDownloaded() = runTest {
        installer.allowed = false
        val updates = offered()
        updates.update()
        runCurrent()
        assertEquals(UpdateState.NotAllowed(offered), updates.state.value)
        assertEquals(0, downloader.downloads)
        updates.openSettings()
        assertEquals(1, installer.settingsOpened)
    }

    @Test
    fun allowedInTheSettingsItGoesOnByItself() = runTest {
        installer.allowed = false
        val updates = offered()
        updates.update()
        updates.openSettings()
        comeBack()
        assertEquals(UpdateState.NotAllowed(offered), updates.state.value)
        installer.allowed = true
        comeBack()
        assertEquals(UpdateState.Downloading(offered, 500, 1_000), updates.state.value)
    }

    @Test
    fun comingBackStartsNothingThatWasNotAskedFor() = runTest {
        val updates = offered()
        comeBack()
        assertEquals(UpdateState.Ready(offered), updates.state.value)
        assertEquals(0, downloader.downloads)
    }
}
