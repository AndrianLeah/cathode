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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private const val HOUR = 60 * 60 * 1_000L
private const val DAY = 24 * HOUR
private const val MINUTE = 60 * 1_000L

@RunWith(RobolectricTestRunner::class)
@OptIn(ExperimentalCoroutinesApi::class)
class GitHubUpdatesTest {
    @get:Rule val folder = TemporaryFolder()

    /** The downloaded file, there until whoever holds it deletes it. */
    private val apk by lazy { folder.newFile("cathode-1.1.0.apk") }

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
        override val events = MutableSharedFlow<InstallEvent>(extraBufferCapacity = 8)
        override val inFront = MutableStateFlow(true)
        var allowed = true
        var takes = true

        /** Whether the APK has a profile that this Android takes. */
        var hasProfile = false
        var whileInstalling = {}

        /** Each APK handed over, and whether its profile went along. */
        val installed = mutableListOf<Pair<File, Boolean>>()
        val abandoned = mutableListOf<Int>()

        /** The sessions whose question was opened. */
        val opened = mutableListOf<Int>()
        var settingsOpened = 0
        override fun canInstall() = allowed
        override fun install(apk: File, profiled: Boolean, created: (Int, Boolean) -> Unit): Boolean {
            installed += apk to (profiled && hasProfile)
            created(installed.size, profiled && hasProfile)
            whileInstalling()
            return takes
        }

        override fun abandon(session: Int) {
            abandoned += session
        }

        override fun openSettings() {
            settingsOpened++
        }

        fun question(session: Int, opens: Boolean = true) = events.tryEmit(
            InstallEvent.Question(session) {
                opened += session
                opens
            },
        )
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
        downloader.end.complete(Download.Done(apk))
        runCurrent()
    }

    /** Android's question is open over Cathode. */
    private fun TestScope.questioned(): GitHubUpdates = installing().also {
        ask(1)
        screen(false)
    }

    private fun TestScope.say(event: InstallEvent) {
        installer.events.tryEmit(event)
        runCurrent()
    }

    private fun TestScope.ask(session: Int, opens: Boolean = true) {
        installer.question(session, opens)
        runCurrent()
    }

    private fun TestScope.screen(inFront: Boolean) {
        installer.inFront.value = inFront
        runCurrent()
    }

    private fun TestScope.comeBack() {
        screen(false)
        screen(true)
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
        latest = null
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
        downloader.end.complete(Download.Done(apk))
        runCurrent()
        assertEquals(1, downloader.downloads)
        assertEquals(listOf(apk to false), installer.installed)
        assertFalse("the session has its copy", apk.exists())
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
        say(InstallEvent.Cancelled(1))
        assertEquals(UpdateState.Ready(offered), updates.state.value)
    }

    @Test
    fun anInstallThatFailsIsSaid() = runTest {
        val updates = installing()
        say(InstallEvent.Failed(1))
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
        downloader.end.complete(Download.Done(apk))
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
        downloader.end.complete(Download.Done(apk))
        runCurrent()
        assertEquals(UpdateState.Unknown, updates.state.value)
        assertEquals(emptyList<Pair<File, Boolean>>(), installer.installed)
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

    @Test
    fun anOfferNotAnsweredIsShownAgainAfterARestart() = runTest {
        offered()
        now += MINUTE
        val next = updates()
        look(next)
        assertEquals(UpdateState.Ready(offered), next.state.value)
        assertEquals(2, asked)
        // Once found again, it is the day's.
        look(next)
        assertEquals(2, asked)
    }

    @Test
    fun anOfferThatWasInstalledMeanwhileIsNotLookedForAgain() = runTest {
        offered()
        look(updates(Version(1, 1, 0)))
        assertEquals(1, asked)
    }

    @Test
    fun aRestartWithNoNetworkAsksOnceAnHourForTheOfferNotAnswered() = runTest {
        offered()
        error = IOException("offline")
        val next = updates()
        look(next)
        look(next)
        assertEquals(2, asked)
        now += HOUR
        look(next)
        assertEquals(3, asked)
    }

    /** Android 11 kills the app as the permission is given: the next run goes on. */
    @Test
    fun allowedAndKilledTheNextRunGoesOnByItself() = runTest {
        installer.allowed = false
        offered().update()
        installer.allowed = true
        now += 10 * MINUTE - 1
        val next = updates()
        look(next)
        assertEquals(UpdateState.Downloading(offered, 500, 1_000), next.state.value)
        assertEquals(1, downloader.downloads)
    }

    @Test
    fun killedAndStillNotAllowedNothingIsDownloaded() = runTest {
        installer.allowed = false
        offered().update()
        val next = updates()
        look(next)
        assertEquals(UpdateState.Ready(offered), next.state.value)
        assertEquals(0, downloader.downloads)
    }

    @Test
    fun allowedMuchLaterItIsOnlyOffered() = runTest {
        installer.allowed = false
        offered().update()
        installer.allowed = true
        now += 10 * MINUTE
        val next = updates()
        look(next)
        assertEquals(UpdateState.Ready(offered), next.state.value)
        assertEquals(0, downloader.downloads)
    }

    @Test
    fun whatWasWantedIsForgottenWithLater() = runTest {
        installer.allowed = false
        val updates = offered()
        updates.update()
        updates.later()
        installer.allowed = true
        val next = updates()
        look(next)
        assertEquals(UpdateState.Unknown, next.state.value)
        assertEquals(1, asked)
    }

    @Test
    fun whatWasWantedGoesPastAnEarlierLater() = runTest {
        val updates = offered()
        updates.later()
        look(updates, asked = true)
        installer.allowed = false
        updates.update()
        installer.allowed = true
        val next = updates()
        look(next)
        assertEquals(1, downloader.downloads)
    }

    @Test
    fun whatWasWantedIsDoneOnce() = runTest {
        installer.allowed = false
        offered().update()
        installer.allowed = true
        look(updates())
        look(updates())
        assertEquals(1, downloader.downloads)
    }

    @Test
    fun androidsQuestionIsOpenedOverCathode() = runTest {
        val updates = installing()
        ask(1)
        assertEquals(listOf(1), installer.opened)
        assertEquals(UpdateState.Installing(offered), updates.state.value)
    }

    @Test
    fun aQuestionThatCannotBeOpenedIsAFailure() = runTest {
        val updates = installing()
        ask(1, opens = false)
        assertEquals(UpdateState.Failed(offered), updates.state.value)
    }

    /** Home during the download: the question would open over another app, or not at all. */
    @Test
    fun aQuestionWithNoScreenInFrontIsGivenUp() = runTest {
        val updates = installing()
        screen(false)
        ask(1)
        assertEquals(emptyList<Int>(), installer.opened)
        assertEquals(listOf(1), installer.abandoned)
        assertEquals(UpdateState.Ready(offered), updates.state.value)
    }

    @Test
    fun laterWhileTheApkIsHandedOverOpensNoQuestion() = runTest {
        val updates = offered()
        installer.whileInstalling = { updates.later() }
        updates.update()
        downloader.end.complete(Download.Done(apk))
        runCurrent()
        ask(1)
        assertEquals(emptyList<Int>(), installer.opened)
        assertEquals(listOf(1), installer.abandoned)
        assertEquals(UpdateState.Unknown, updates.state.value)
        assertFalse(apk.exists())
    }

    @Test
    fun whatAnOldSessionSaysChangesNothing() = runTest {
        val updates = installing()
        say(InstallEvent.Cancelled(7))
        say(InstallEvent.Failed(7))
        ask(7)
        assertEquals(listOf(7), installer.abandoned)
        assertEquals(emptyList<Int>(), installer.opened)
        assertEquals(UpdateState.Installing(offered), updates.state.value)
    }

    /** Home at Android's question sends no word. */
    @Test
    fun backWithoutAnAnswerTheOfferReturnsAfterAWhile() = runTest {
        val updates = questioned()
        screen(true)
        advanceTimeBy(19_999)
        assertEquals(UpdateState.Installing(offered), updates.state.value)
        advanceTimeBy(2)
        assertEquals(UpdateState.Ready(offered), updates.state.value)
    }

    @Test
    fun anAnswerInTimeStands() = runTest {
        val updates = questioned()
        screen(true)
        say(InstallEvent.Failed(1))
        advanceTimeBy(30_000)
        assertEquals(UpdateState.Failed(offered), updates.state.value)
    }

    @Test
    fun beforeTheQuestionComingBackStartsNoWait() = runTest {
        val updates = installing()
        comeBack()
        advanceTimeBy(30_000)
        assertEquals(UpdateState.Installing(offered), updates.state.value)
    }

    @Test
    fun aRefusedProfileIsLeftOutAndTheApkInstalledAlone() = runTest {
        installer.hasProfile = true
        val updates = installing()
        assertTrue("the APK stays until Android has answered", apk.exists())
        say(InstallEvent.Failed(1))
        assertEquals(listOf(apk to true, apk to false), installer.installed)
        assertEquals(UpdateState.Installing(offered), updates.state.value)
        assertFalse(apk.exists())
        ask(2)
        assertEquals(listOf(2), installer.opened)
        say(InstallEvent.Failed(2))
        assertEquals(UpdateState.Failed(offered), updates.state.value)
        assertEquals(2, installer.installed.size)
    }

    @Test
    fun cancelIsNotTriedAgainAndLeavesNoFile() = runTest {
        installer.hasProfile = true
        val updates = installing()
        say(InstallEvent.Cancelled(1))
        assertEquals(1, installer.installed.size)
        assertFalse(apk.exists())
        assertEquals(UpdateState.Ready(offered), updates.state.value)
    }

    @Test
    fun aProfiledApkGivenUpLeavesNoFile() = runTest {
        installer.hasProfile = true
        installing()
        screen(false)
        ask(1)
        assertFalse(apk.exists())
    }
}
