package io.github.andrianleah.cathode.core.engine

import android.app.Application
import android.net.ConnectivityManager
import android.net.Network
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit

/**
 * Rests that the network ends as it comes: a TV that has just started has none yet, and a phone would look in vain for
 * one that rests for half a minute more. Make it once: Android tells it of the network from then on.
 */
internal class UntilOnline(app: Application) {
    private val came = Semaphore(0)

    init {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) = came.release()
        }
        app.getSystemService(ConnectivityManager::class.java).registerDefaultNetworkCallback(callback)
    }

    /** For [ms], or until a network comes, or not at all if one has come since the last rest. True when one has. */
    fun rest(ms: Long): Boolean = came.tryAcquire(ms, TimeUnit.MILLISECONDS).also { came.drainPermits() }
}
