package io.github.andrianleah.cathode.core.engine

import android.app.Application
import android.net.ConnectivityManager
import androidx.test.core.app.ApplicationProvider
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowNetwork
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A rest that the network ends. */
@RunWith(RobolectricTestRunner::class)
class UntilOnlineTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val rest = UntilOnline(app)
    private val network = shadowOf(app.getSystemService(ConnectivityManager::class.java)).networkCallbacks.single()

    private fun comes() = network.onAvailable(ShadowNetwork.newInstance(1))

    @Test
    fun `it lasts as long as it is asked to`() {
        assertFalse(rest.rest(20))
    }

    @Test
    fun `a network that comes ends it, and only that one`() {
        val resting = Executors.newSingleThreadExecutor().submit<Boolean> { rest.rest(60_000) }
        comes()
        assertEquals(true, resting.get(5, TimeUnit.SECONDS))
        assertFalse(rest.rest(20))
    }

    @Test
    fun `one that came while the line was being asked for counts, and several are one`() {
        repeat(3) { comes() }
        assertTrue(rest.rest(60_000))
        assertFalse(rest.rest(20))
    }
}
