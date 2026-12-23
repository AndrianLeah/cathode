package io.github.andrianleah.cathode

import android.app.Application
import android.content.pm.ApplicationInfo
import androidx.test.core.app.ApplicationProvider
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser
import kotlin.test.Test
import kotlin.test.assertEquals

/** A sign-in stays on the TV it was made on: Android copies nothing of Cathode's to the cloud or to another device. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class BackupTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()

    @Test
    fun `Android's backup is off`() {
        assertEquals(0, app.applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP)
    }

    @Test
    fun `no kind of data goes to the cloud or to a new device`() {
        val excluded = mutableMapOf<String, MutableSet<String>>()
        app.resources.getXml(R.xml.data_extraction_rules).use { rules ->
            var part = ""
            while (rules.next() != XmlPullParser.END_DOCUMENT) {
                if (rules.eventType != XmlPullParser.START_TAG) continue
                when (rules.name) {
                    "cloud-backup", "device-transfer" -> part = rules.name
                    "exclude" -> excluded.getOrPut(part, ::mutableSetOf) += rules.getAttributeValue(null, "domain")
                }
            }
        }
        val all = setOf(
            "root", "file", "database", "sharedpref", "external",
            "device_root", "device_file", "device_database", "device_sharedpref",
        )
        assertEquals(mapOf("cloud-backup" to all, "device-transfer" to all), excluded.mapValues { it.value.toSet() })
    }
}
