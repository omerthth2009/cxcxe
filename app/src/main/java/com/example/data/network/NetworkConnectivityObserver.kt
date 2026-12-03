package com.example.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Shared connectivity monitor backed by ConnectivityManager.NetworkCallback.
 * Provides a reactive StateFlow<Boolean> for offline banners and auto-sync triggers.
 */
object NetworkConnectivityObserver {
    @Volatile
    private var stateFlow: MutableStateFlow<Boolean>? = null
    @Volatile
    private var sharedReadOnlyFlow: StateFlow<Boolean>? = null
    @Volatile
    private var registered = false
    private val lock = Any()

    fun isCurrentlyOnline(context: Context): Boolean {
        val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val activeNetwork = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false
        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val validated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        return evaluateCapabilities(hasInternet = hasInternet, isValidated = validated)
    }

    internal fun evaluateCapabilities(hasInternet: Boolean, isValidated: Boolean): Boolean =
        hasInternet && isValidated

    fun observeOnlineStatus(context: Context): StateFlow<Boolean> {
        sharedReadOnlyFlow?.let { existing ->
            if (registered) return existing
        }
        val appCtx = context.applicationContext
        val flow = stateFlow ?: synchronized(lock) {
            stateFlow ?: MutableStateFlow(isCurrentlyOnline(appCtx)).also { created ->
                stateFlow = created
                sharedReadOnlyFlow = created.asStateFlow()
            }
        }
        if (!registered) {
            synchronized(lock) {
                if (!registered) {
                    flow.value = isCurrentlyOnline(appCtx)
                    registered = registerCallback(appCtx, flow)
                }
            }
        }
        return sharedReadOnlyFlow ?: flow.asStateFlow()
    }

    private fun registerCallback(appCtx: Context, flow: MutableStateFlow<Boolean>): Boolean {
        val cm = appCtx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        return runCatching {
            cm.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    flow.value = isCurrentlyOnline(appCtx)
                }

                override fun onCapabilitiesChanged(
                    network: Network,
                    networkCapabilities: NetworkCapabilities,
                ) {
                    val hasInternet = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    val validated = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                    flow.value = evaluateCapabilities(hasInternet = hasInternet, isValidated = validated)
                }

                override fun onLost(network: Network) {
                    flow.value = isCurrentlyOnline(appCtx)
                }

                override fun onUnavailable() {
                    flow.value = false
                }
            })
            true
        }.getOrDefault(false)
    }
}
