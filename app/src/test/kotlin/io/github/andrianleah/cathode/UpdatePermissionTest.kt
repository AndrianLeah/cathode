package io.github.andrianleah.cathode

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import kotlin.test.assertContains
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class UpdatePermissionTest {
    /** `:core:engine`'s manifest takes it away from the engine's libraries, and must not take it from `:core:update`. */
    @Test
    fun theMergedManifestAsksToInstall() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        assertContains(info.requestedPermissions.orEmpty().toList(), Manifest.permission.REQUEST_INSTALL_PACKAGES)
    }
}
