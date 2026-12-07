package com.pointtracker.online.data.net

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

enum class NetState { UNKNOWN, ONLINE, OFFLINE }

/**
 * Reports whether the phone has a usable connection. This drives what the app tells the user about
 * the map; the GPS and the saved places keep working either way.
 */
class NetWatcher(private val context: Context) {

    private val cm: ConnectivityManager? =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    fun current(): NetState {
        val manager = cm ?: return NetState.UNKNOWN
        return try {
            val network = manager.activeNetwork ?: return NetState.OFFLINE
            val caps = manager.getNetworkCapabilities(network) ?: return NetState.OFFLINE
            if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            ) NetState.ONLINE else NetState.OFFLINE
        } catch (_: Throwable) {
            NetState.UNKNOWN
        }
    }

    fun watch(): Flow<NetState> = callbackFlow {
        val manager = cm
        if (manager == null) {
            trySend(NetState.UNKNOWN)
            awaitClose { }
            return@callbackFlow
        }
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(current())
            }

            override fun onLost(network: Network) {
                trySend(current())
            }

            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                trySend(current())
            }

            override fun onUnavailable() {
                trySend(NetState.OFFLINE)
            }
        }
        try {
            manager.registerDefaultNetworkCallback(callback)
        } catch (_: Throwable) {
            trySend(current())
        }
        trySend(current())
        awaitClose {
            try {
                manager.unregisterNetworkCallback(callback)
            } catch (_: Throwable) {
            }
        }
    }.distinctUntilChanged()
}
