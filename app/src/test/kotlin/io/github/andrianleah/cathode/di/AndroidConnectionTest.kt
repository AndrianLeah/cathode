package io.github.andrianleah.cathode.di

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowNetworkCapabilities
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class AndroidConnectionTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val manager = context.getSystemService(ConnectivityManager::class.java)
    private val network = manager.activeNetwork!!

    private fun capabilities(internet: Boolean): NetworkCapabilities = ShadowNetworkCapabilities.newInstance().also {
        if (internet) shadowOf(it).addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    @Test
    fun `the present state comes first`() = runTest {
        shadowOf(manager).setNetworkCapabilities(network, capabilities(internet = true))
        assertEquals(true, AndroidConnection(context).online.first())

        shadowOf(manager).setNetworkCapabilities(network, capabilities(internet = false))
        assertEquals(false, AndroidConnection(context).online.first())

        shadowOf(manager).setDefaultNetworkActive(false)
        shadowOf(manager).setActiveNetworkInfo(null)
        assertEquals(false, AndroidConnection(context).online.first())
    }

    @Test
    fun `it follows the network as it goes and comes back`() = runTest {
        shadowOf(manager).setNetworkCapabilities(network, capabilities(internet = true))
        val seen = mutableListOf<Boolean>()
        val following = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            AndroidConnection(context).online.collect { seen += it }
        }
        val callback = shadowOf(manager).networkCallbacks.single()

        callback.onLost(network)
        callback.onAvailable(network) // Joined, but nothing answers yet.
        callback.onCapabilitiesChanged(network, capabilities(internet = false))
        callback.onCapabilitiesChanged(network, capabilities(internet = true))
        callback.onCapabilitiesChanged(network, capabilities(internet = true))
        assertEquals(listOf(true, false, true), seen)

        following.cancel()
        assertEquals(emptySet(), shadowOf(manager).networkCallbacks)
    }
}
