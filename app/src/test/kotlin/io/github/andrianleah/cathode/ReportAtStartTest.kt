package io.github.andrianleah.cathode

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import io.github.andrianleah.cathode.core.model.Channel
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** At which starts the report of a crash may come before the pages. */
@RunWith(RobolectricTestRunner::class)
class ReportAtStartTest {
    private fun may(restored: Boolean = false, first: Boolean = true, intent: Intent = Intent(Intent.ACTION_MAIN)) =
        intent.mayBeginWithReport(restored, first)

    @Test
    fun `it may when Cathode is opened, and when Android opens it again after a crash of the player`() {
        assertTrue(may())
        assertTrue(may(first = false), "opened again, the crash of a start for a cast still waits")
        assertTrue(may(restored = true), "the pages under a player that crashed come back by themselves, in a new process")
    }

    @Test
    fun `it doesn't come over pages that only change, as with the size of the screen`() {
        assertFalse(may(restored = true, first = false))
    }

    @Test
    fun `a video, a channel and the scripts have no report before them`() {
        assertFalse(may(intent = Intent().putExtra(MainActivity.EXTRA_VIDEO_ID, "aaaaaaaaaaa")))
        assertFalse(may(intent = Intent().putExtra(MainActivity.EXTRA_SMOKE, true)))
        assertFalse(may(intent = Intent().putExtra(MainActivity.EXTRA_COMPACT, false)))
        assertFalse(may(intent = ApplicationProvider.getApplicationContext<Context>().pageOf(Channel("a", "Polar Notes", "", null))))
    }
}
