package io.github.andrianleah.cathode.core.update

import android.app.Activity
import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageInstaller
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import java.io.File
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
@OptIn(ExperimentalCoroutinesApi::class)
class UpdateInstallerTest {
    private val context: Application = ApplicationProvider.getApplicationContext()
    private val installer = UpdateInstaller(context)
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

    @Test
    fun theApkGoesIntoASessionOfThisAppAndIsDeleted() {
        allow(true)
        val file = apk()
        assertTrue(installer.install(file))
        assertEquals(context.packageName, sessions().single().appPackageName)
        assertFalse(file.exists())
    }

    @Test
    fun aSessionThatCannotBeWrittenIsGivenUp() {
        allow(true)
        assertFalse(installer.install(File(context.cacheDir, "gone.apk")))
        assertEquals(0, sessions().size)
    }

    @Test
    fun theReceiverIsNotExported() {
        val receiver = context.packageManager.getReceiverInfo(ComponentName(context, UpdateInstallReceiver::class.java), 0)
        assertFalse(receiver.exported)
    }

    @Test
    fun androidsQuestionIsOpened() {
        end(PackageInstaller.STATUS_PENDING_USER_ACTION, Intent("android.content.pm.action.CONFIRM_INSTALL"))
        val started = shadowOf(context).nextStartedActivity
        assertEquals("android.content.pm.action.CONFIRM_INSTALL", started.action)
        assertTrue(started.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
    }

    @Test
    fun cancelledAndFailedAreToldAndSuccessIsNot() = runTest(UnconfinedTestDispatcher()) {
        val ends = mutableListOf<InstallOutcome>()
        backgroundScope.launch { installer.outcomes.toList(ends) }
        end(PackageInstaller.STATUS_SUCCESS)
        end(PackageInstaller.STATUS_FAILURE_ABORTED)
        end(PackageInstaller.STATUS_FAILURE_STORAGE)
        // A question that Android does not give cannot be asked.
        end(PackageInstaller.STATUS_PENDING_USER_ACTION)
        assertEquals(listOf(InstallOutcome.Cancelled, InstallOutcome.Failed, InstallOutcome.Failed), ends)
    }

    @Test
    fun comingBackToTheAppIsTold() = runTest(UnconfinedTestDispatcher()) {
        var returns = 0
        backgroundScope.launch { installer.returns.collect { returns++ } }
        Robolectric.buildActivity(Activity::class.java).setup()
        assertEquals(1, returns)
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
            .putExtra(Intent.EXTRA_INTENT, confirm),
    )
}
