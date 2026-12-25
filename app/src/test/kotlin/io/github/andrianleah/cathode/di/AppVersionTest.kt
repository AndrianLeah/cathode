package io.github.andrianleah.cathode.di

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlin.test.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class AppVersionTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun shown(name: String): String {
        shadowOf(context.packageManager).getInternalMutablePackageInfo(context.packageName).versionName = name
        return EngineModule.version(context).name
    }

    @Test
    fun peopleReadNoLastZero() {
        assertEquals("1.0", shown("1.0.0"))
        assertEquals("1.0.1", shown("1.0.1"))
        assertEquals("0.1", shown("0.1.0"))
        assertEquals("0.1.0-dev", shown("0.1.0-dev"))
    }
}
