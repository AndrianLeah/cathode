package io.github.andrianleah.cathode.core.engine

import android.app.Application
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.liskovsoft.sharedutils.helpers.MessageHelpers
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowToast
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals

/** Of all that the engine says in Android's own look, nothing comes over Cathode: see `res/values/engine_messages.xml`. */
@RunWith(RobolectricTestRunner::class)
class EngineMessagesTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()

    private fun assertNothingShows() {
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(0, ShadowToast.shownToastCount(), "Shown: ${ShadowToast.getTextOfLatestToast()}")
    }

    @Test
    fun `a message does not show, short or long, once or again`() {
        repeat(2) {
            MessageHelpers.showMessage(app, "Please wait…")
            MessageHelpers.showLongMessage(app, "%s. Attempt: %s", "The server stopped sending media", it)
            assertNothingShows()
        }
    }

    @Test
    fun `nor does one from another thread`() {
        thread { MessageHelpers.showLongMessage(app, "The suggestions did not load") }.join()
        assertNothingShows()
    }
}
