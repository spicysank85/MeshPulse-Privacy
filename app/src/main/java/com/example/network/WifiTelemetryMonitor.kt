package com.example.network

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import java.net.Inet4Address

/**
 * Observes real Android ConnectivityManager + WifiManager telemetry.
 * Tracks live RSSI history and BSSID roaming events as the user walks between mesh points.
 */
class WifiTelemetryMonitor(private val context: Context) {

    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    @Suppress("DEPRECATION")
    private val wifiManager =
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager

    private val _telemetry = MutableStateFlow(WifiTelemetry())
    val telemetry: StateFlow<WifiTelemetry> = _telemetry.asStateFlow()

    @Volatile
    private var latestWifiInfo: WifiInfo? = null

    @Volatile
    private var latestCapabilities: NetworkCapabilities? = null

    @Volatile
    private var latestLinkProperties: LinkProperties? = null

    private var lastKnownBssid: String? = null
    private var roamedFromBssid: String? = null
    private var roamedTimestampMs: Long? = null
    private val rssiBuffer = ArrayDeque<Int>(MAX_RSSI_SAMPLES)

    fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun observeTelemetry(): Flow<WifiTelemetry> = channelFlow {
        val callback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            object : ConnectivityManager.NetworkCallback(FLAG_INCLUDE_LOCATION_INFO) {
                override fun onAvailable(network: Network) {
                    refreshFromActiveNetwork()
                    trySend(_telemetry.value)
                }

                override fun onCapabilitiesChanged(
                    network: Network,
                    networkCapabilities: NetworkCapabilities
                ) {
                    latestCapabilities = networkCapabilities
                    val info = networkCapabilities.transportInfo as? WifiInfo
                    if (info != null) {
                        latestWifiInfo = info
                    }
                    emitSnapshot()
                    trySend(_telemetry.value)
                }

                override fun onLinkPropertiesChanged(
                    network: Network,
                    linkProperties: LinkProperties
                ) {
                    latestLinkProperties = linkProperties
                    emitSnapshot()
                    trySend(_telemetry.value)
                }

                override fun onLost(network: Network) {
                    latestWifiInfo = null
                    latestCapabilities = null
                    latestLinkProperties = null
                    emitSnapshot()
                    trySend(_telemetry.value)
                }
            }
        } else {
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    refreshFromActiveNetwork()
                    trySend(_telemetry.value)
                }

                override fun onCapabilitiesChanged(
                    network: Network,
                    networkCapabilities: NetworkCapabilities
                ) {
                    latestCapabilities = networkCapabilities
                    emitSnapshot()
                    trySend(_telemetry.value)
                }

                override fun onLinkPropertiesChanged(
                    network: Network,
                    linkProperties: LinkProperties
                ) {
                    latestLinkProperties = linkProperties
                    emitSnapshot()
                    trySend(_telemetry.value)
                }

                override fun onLost(network: Network) {
                    latestWifiInfo = null
                    latestCapabilities = null
                    latestLinkProperties = null
                    emitSnapshot()
                    trySend(_telemetry.value)
                }
            }
        }

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()

        runCatching {
            connectivityManager.registerNetworkCallback(request, callback)
        }

        // Initial read
        refreshFromActiveNetwork()
        send(_telemetry.value)

        // Poll every 1.2s so RSSI & BSSID roaming update smoothly while walking between rooms
        val pollJob = launch {
            while (true) {
                delay(1_200L)
                refreshFromActiveNetwork()
                send(_telemetry.value)
            }
        }

        awaitClose {
            pollJob.cancel()
            runCatching { connectivityManager.unregisterNetworkCallback(callback) }
        }
    }

    fun refreshNow() {
        refreshFromActiveNetwork()
    }

    private fun refreshFromActiveNetwork() {
        val activeNetwork = connectivityManager.activeNetwork
        if (activeNetwork != null) {
            latestCapabilities = connectivityManager.getNetworkCapabilities(activeNetwork)
            latestLinkProperties = connectivityManager.getLinkProperties(activeNetwork)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val transportInfo = latestCapabilities?.transportInfo
                if (transportInfo is WifiInfo) {
                    latestWifiInfo = transportInfo
                }
            }
        } else {
            latestCapabilities = null
            latestLinkProperties = null
            latestWifiInfo = null
        }

        // Fallback to WifiManager.connectionInfo if needed (handles pre-S and masked cases)
        val isWifi = latestCapabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        if (isWifi) {
            @Suppress("DEPRECATION")
            val wmInfo = runCatching { wifiManager.connectionInfo }.getOrNull()
            if (wmInfo != null) {
                // Prefer WifiInfo with real SSID/BSSID if callback returned null
                val currentBssid = latestWifiInfo?.bssid
                if (latestWifiInfo == null || currentBssid == null || currentBssid == "02:00:00:00:00:00") {
                    latestWifiInfo = wmInfo
                } else {
                    // Still keep freshest RSSI reading from WifiManager
                    if (wmInfo.rssi != -127 && wmInfo.rssi in -120..-1) {
                        latestWifiInfo = wmInfo
                    }
                }
            }
        }

        emitSnapshot()
    }

    private fun emitSnapshot() {
        val caps = latestCapabilities
        val hasInternet = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        val networkType = when {
            caps == null || !hasInternet -> ActiveNetworkType.OFFLINE
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> ActiveNetworkType.WIFI
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> ActiveNetworkType.CELLULAR
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> ActiveNetworkType.ETHERNET
            else -> ActiveNetworkType.OTHER
        }

        val hasPerm = hasLocationPermission()
        val wifiInfo = if (networkType == ActiveNetworkType.WIFI) latestWifiInfo else null

        val rawSsid = wifiInfo?.ssid?.trim('"')
        val cleanSsid = rawSsid?.takeIf {
            it.isNotBlank() && !it.equals("<unknown ssid>", ignoreCase = true)
        }
        val rawBssid = wifiInfo?.bssid
        val cleanBssid = rawBssid?.takeIf {
            it.isNotBlank() && it != "02:00:00:00:00:00"
        }?.uppercase()

        val rssi = wifiInfo?.rssi?.takeIf { it in -120..-1 }
        if (rssi != null) {
            if (rssiBuffer.size >= MAX_RSSI_SAMPLES) rssiBuffer.removeFirst()
            rssiBuffer.addLast(rssi)
        } else if (networkType != ActiveNetworkType.WIFI) {
            rssiBuffer.clear()
        }

        // Detect real BSSID mesh node roaming!
        if (cleanBssid != null) {
            if (lastKnownBssid != null && lastKnownBssid != cleanBssid) {
                roamedFromBssid = lastKnownBssid
                roamedTimestampMs = System.currentTimeMillis()
            }
            lastKnownBssid = cleanBssid
        }

        val frequency = wifiInfo?.frequency?.takeIf { it > 0 }
        @Suppress("DEPRECATION")
        val legacyLinkSpeed = wifiInfo?.linkSpeed?.takeIf { it > 0 }
        val rxSpeed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            wifiInfo?.rxLinkSpeedMbps?.takeIf { it > 0 }
        } else null
        val txSpeed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            wifiInfo?.txLinkSpeedMbps?.takeIf { it > 0 }
        } else null

        val standard = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && wifiInfo != null) {
            WifiTelemetry.standardLabelFromInt(wifiInfo.wifiStandard)
        } else null

        // Extract IPv4 local address and default gateway from LinkProperties
        val lp = latestLinkProperties
        val localIp = lp?.linkAddresses
            ?.mapNotNull { it.address }
            ?.firstOrNull { it is Inet4Address }
            ?.hostAddress
        val gatewayIp = lp?.routes
            ?.firstOrNull { it.isDefaultRoute && it.gateway is Inet4Address }
            ?.gateway
            ?.hostAddress
            ?: lp?.routes
                ?.firstOrNull { it.gateway is Inet4Address && !it.gateway!!.isAnyLocalAddress }
                ?.gateway
                ?.hostAddress

        val isHidden = networkType == ActiveNetworkType.WIFI && (cleanSsid == null || cleanBssid == null)

        // Expire roam notice banner after 8 seconds
        val now = System.currentTimeMillis()
        val activeRoamFrom = if (roamedTimestampMs != null && now - roamedTimestampMs!! < 8_000L) {
            roamedFromBssid
        } else {
            null
        }

        _telemetry.value = WifiTelemetry(
            networkType = networkType,
            isConnected = hasInternet,
            ssid = cleanSsid,
            bssid = cleanBssid,
            rssiDbm = rssi,
            frequencyMhz = frequency,
            linkSpeedMbps = legacyLinkSpeed,
            rxLinkSpeedMbps = rxSpeed,
            txLinkSpeedMbps = txSpeed,
            wifiStandardLabel = standard,
            localIp = localIp,
            gatewayIp = gatewayIp,
            hasLocationPermission = hasPerm,
            isLocationHidden = isHidden,
            rssiHistory = rssiBuffer.toList(),
            lastBssidRoamedFrom = activeRoamFrom,
            roamedTimestampMs = if (activeRoamFrom != null) roamedTimestampMs else null,
            updatedAtMs = now
        )
    }

    companion object {
        private const val MAX_RSSI_SAMPLES = 36
    }
}
