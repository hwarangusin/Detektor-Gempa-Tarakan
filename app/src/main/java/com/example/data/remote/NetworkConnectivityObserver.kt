package com.example.data.remote

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ConnectionTransport(val label: String) {
    WIFI("WiFi"),
    CELLULAR("Jaringan Seluler"),
    OTHER("Internet"),
    OFFLINE("Offline")
}

data class NetworkStatusState(
    val isConnected: Boolean = false,
    val transport: ConnectionTransport = ConnectionTransport.OFFLINE
) {
    val statusText: String
        get() = when (transport) {
            ConnectionTransport.WIFI -> "Terhubung: WiFi"
            ConnectionTransport.CELLULAR -> "Terhubung: Jaringan Seluler"
            ConnectionTransport.OTHER -> "Terhubung: Internet"
            ConnectionTransport.OFFLINE -> "Offline • Tidak ada koneksi"
        }
}

class NetworkConnectivityObserver(context: Context) {
    private val appContext = context.applicationContext ?: context
    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val _networkStatus = MutableStateFlow(readCurrentNetworkStatus())
    val networkStatus: StateFlow<NetworkStatusState> = _networkStatus.asStateFlow()

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _networkStatus.value = readCurrentNetworkStatus()
        }

        override fun onLost(network: Network) {
            _networkStatus.value = readCurrentNetworkStatus()
        }

        override fun onCapabilitiesChanged(
            network: Network,
            networkCapabilities: NetworkCapabilities
        ) {
            _networkStatus.value = fromCapabilities(networkCapabilities)
        }
    }

    init {
        runCatching {
            connectivityManager?.registerDefaultNetworkCallback(callback)
        }
    }

    fun refreshNow(): NetworkStatusState {
        val current = readCurrentNetworkStatus()
        _networkStatus.value = current
        return current
    }

    fun unregister() {
        runCatching {
            connectivityManager?.unregisterNetworkCallback(callback)
        }
    }

    private fun readCurrentNetworkStatus(): NetworkStatusState {
        val cm = connectivityManager ?: return NetworkStatusState(
            isConnected = false,
            transport = ConnectionTransport.OFFLINE
        )
        val activeNetwork = cm.activeNetwork ?: return NetworkStatusState(
            isConnected = false,
            transport = ConnectionTransport.OFFLINE
        )
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return NetworkStatusState(
            isConnected = false,
            transport = ConnectionTransport.OFFLINE
        )
        return fromCapabilities(caps)
    }

    companion object {
        fun fromCapabilities(caps: NetworkCapabilities): NetworkStatusState {
            val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            val validatedOrNotRestricted =
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) ||
                    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_RESTRICTED)
            if (!hasInternet || !validatedOrNotRestricted) {
                return NetworkStatusState(isConnected = false, transport = ConnectionTransport.OFFLINE)
            }
            val transport = when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> ConnectionTransport.CELLULAR
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> ConnectionTransport.WIFI
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> ConnectionTransport.OTHER
                else -> ConnectionTransport.OTHER
            }
            return NetworkStatusState(isConnected = true, transport = transport)
        }
    }
}
