package io.github.andrianleah.cathode.di

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import io.github.andrianleah.cathode.core.model.Connection
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/** The connection as Android sees it: online once the network in use has been seen to reach the internet. */
internal class AndroidConnection(context: Context) : Connection {
    private val manager = context.getSystemService(ConnectivityManager::class.java)

    override val online: Flow<Boolean> = callbackFlow {
        trySend(manager.getNetworkCapabilities(manager.activeNetwork).reachesInternet())
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                trySend(networkCapabilities.reachesInternet())
            }

            override fun onLost(network: Network) {
                trySend(false)
            }
        }
        manager.registerDefaultNetworkCallback(callback)
        awaitClose { manager.unregisterNetworkCallback(callback) }
    }.distinctUntilChanged()

    private fun NetworkCapabilities?.reachesInternet() =
        this?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
}
