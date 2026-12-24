package io.github.andrianleah.cathode.core.update

import android.app.Activity
import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageInstaller
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

private const val SESSION = 42

@RunWith(RobolectricTestRunner::class)
@OptIn(ExperimentalCoroutinesApi::class)
class UpdateInstallerTest {
    private val context: Application = ApplicationProvider.getApplicationContext()
    private class Player : Activity()

    private val installer = UpdateInstaller(context) { it !is Player }
    private fun apk() = File(context.cacheDir, "cathode-1.2.0.apk").apply { writeBytes(ByteArray(4_096) { 1 }) }
    private fun sessions() = context.packageManager.packageInstaller.allSessions

    private fun allow(on: Boolean) = shadowOf(context.packageManager).setCanRequestPackageInstalls(on)

    @Test
    fun itSaysWhetherCathodeMayInstall() {
        allow(false)
        assertFalse(installer.canInstall())
        allow(true)
        assertTrue(installer.canInstall())
    }

    /** An APK with the compile profile the release build puts in it, or without. */
    private fun zipped(vararg names: String) = File(context.cacheDir, "profiled.apk").apply {
        ZipOutputStream(outputStream()).use { zip ->
            for (name in names) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(name.toByteArray())
            }
        }
    }

    private fun profiledApk() = zipped("classes.dex", "assets/dexopt/baseline.prof", "assets/dexopt/baseline.profm")

    private fun install(file: File, profiled: Boolean = true): List<Boolean>? {
        val sessions = mutableListOf<Boolean>()
        val taken = installer.install(file, profiled) { _, withProfile -> sessions += withProfile }
        return sessions.takeIf { taken }
    }

    @Test
    fun theApkGoesIntoASessionOfThisAppAndIsLeftToWhoeverHasIt() {
        allow(true)
        val file = apk()
        assertEquals(listOf(false), install(file))
        assertEquals(context.packageName, sessions().single().appPackageName)
        assertTrue(file.exists())
    }

    @Test
    @Config(sdk = [28, 30])
    fun fromAndroid9To11TheProfileGoesAlong() {
        allow(true)
        assertEquals(listOf(true), install(profiledApk()))
    }

    @Test
    @Config(sdk = [28, 30])
    fun leftOutWhenAskedForTheApkAlone() {
        allow(true)
        assertEquals(listOf(false), install(profiledApk(), profiled = false))
    }

    @Test
    @Config(sdk = [27, 31, 35])
    fun otherAndroidsGetTheApkAlone() {
        allow(true)
        assertEquals(listOf(false), install(profiledApk()))
    }

    @Test
    fun theProfileIsTheApksOwnUnderTheNamesAndroidReads() {
        val entries = ZipInputStream(dexMetadataOf(profiledApk())!!.inputStream()).use { zip ->
            generateSequence { zip.nextEntry }.map { it.name to zip.readBytes().decodeToString() }.toList()
        }
        assertEquals(
            listOf("primary.prof" to "assets/dexopt/baseline.prof", "primary.profm" to "assets/dexopt/baseline.profm"),
            entries,
        )
        assertNull(dexMetadataOf(zipped("classes.dex")))
        assertNull(dexMetadataOf(zipped("assets/dexopt/baseline.prof")))
        assertNull(dexMetadataOf(apk()))
    }

    @Test
    fun theSessionHasTheProfileUnderTheApksName() {
        val dm = ByteArray(3)
        val files = sessionFiles(apk(), dm)
        assertEquals(listOf("base.apk", "base.dm"), files.map { it.name })
        assertArrayEquals(dm, files.last().open().readBytes())
        assertEquals(listOf("base.apk"), sessionFiles(apk(), null).map { it.name })
    }

    @Test
    fun aSessionRefusedWithTheProfileIsMadeAgainWithoutIt() {
        val tried = mutableListOf<Boolean>()
        assertTrue(
            handOver(ByteArray(1)) { profile ->
                tried += profile != null
                profile == null
            },
        )
        assertEquals(listOf(true, false), tried)
        assertFalse(handOver(null) { false })
    }

    @Test
    fun aSessionThatCannotBeWrittenIsGivenUp() {
        allow(true)
        assertNull(install(File(context.cacheDir, "gone.apk")))
        assertEquals(0, sessions().size)
    }

    @Test
    fun whatAnEarlierTryLeftIsGivenUp() {
        allow(true)
        install(apk())
        install(apk())
        assertEquals(1, sessions().size)
    }

    @Test
    fun theReceiverIsNotExported() {
        val receiver = context.packageManager.getReceiverInfo(ComponentName(context, UpdateInstallReceiver::class.java), 0)
        assertFalse(receiver.exported)
    }

    @Test
    fun androidsQuestionIsHandedOnAndOpensOnlyWhenTold() = runTest(UnconfinedTestDispatcher()) {
        val events = mutableListOf<InstallEvent>()
        backgroundScope.launch { installer.events.toList(events) }
        end(PackageInstaller.STATUS_PENDING_USER_ACTION, Intent("android.content.pm.action.CONFIRM_INSTALL"))
        assertNull(shadowOf(context).nextStartedActivity)
        val question = events.single() as InstallEvent.Question
        assertEquals(SESSION, question.session)
        assertTrue(question.open())
        val started = shadowOf(context).nextStartedActivity
        assertEquals("android.content.pm.action.CONFIRM_INSTALL", started.action)
        assertTrue(started.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
    }

    @Test
    fun cancelledAndFailedAreToldAndSuccessIsNot() = runTest(UnconfinedTestDispatcher()) {
        val events = mutableListOf<InstallEvent>()
        backgroundScope.launch { installer.events.toList(events) }
        end(PackageInstaller.STATUS_SUCCESS)
        end(PackageInstaller.STATUS_FAILURE_ABORTED)
        end(PackageInstaller.STATUS_FAILURE_STORAGE)
        // A question that Android does not give cannot be asked.
        end(PackageInstaller.STATUS_PENDING_USER_ACTION)
        assertEquals(
            listOf(InstallEvent.Cancelled(SESSION), InstallEvent.Failed(SESSION), InstallEvent.Failed(SESSION)),
            events,
        )
    }

    @Test
    fun itKnowsWhetherAScreenIsInFront() {
        val screen = Robolectric.buildActivity(Activity::class.java).setup()
        assertTrue(installer.inFront.value)
        screen.pause()
        assertFalse(installer.inFront.value)
        screen.resume()
        assertTrue(installer.inFront.value)
    }

    @Test
    fun thePlayerIsNotOneOfThePages() {
        // A cast may open it first of all.
        val player = Robolectric.buildActivity(Player::class.java).setup()
        assertFalse(installer.inFront.value)
        player.pause()
        val pages = Robolectric.buildActivity(Activity::class.java).setup()
        assertTrue(installer.inFront.value)

        pages.pause()
        player.resume()
        assertFalse(installer.inFront.value)
        player.pause()
        pages.resume()
        assertTrue(installer.inFront.value)
    }

    @Test
    fun theSettingsOfThisAppAreOpened() {
        installer.openSettings()
        // Robolectric has no settings screen: with one that resolves, or without, nothing crashes.
        val started = shadowOf(context).nextStartedActivity
        assertEquals(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, started.action)
        assertEquals("package:${context.packageName}", started.dataString)
    }

    @Test
    fun aTvWithoutThatScreenIsNoCrash() {
        shadowOf(context).checkActivities(true)
        installer.openSettings()
    }

    private fun end(status: Int, confirm: Intent? = null) = UpdateInstallReceiver().onReceive(
        context,
        Intent(context, UpdateInstallReceiver::class.java).putExtra(PackageInstaller.EXTRA_STATUS, status)
            .putExtra(PackageInstaller.EXTRA_SESSION_ID, SESSION).putExtra(Intent.EXTRA_INTENT, confirm),
    )
}
