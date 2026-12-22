package com.example.network

import android.net.wifi.ScanResult

enum class ActiveNetworkType(val label: String) {
    WIFI("Wi-Fi"),
    CELLULAR("Cellular"),
    ETHERNET("Ethernet"),
    OTHER("Connected"),
    OFFLINE("Offline")
}

enum class SignalQuality(val label: String) {
    OPTIMAL("Optimal"),
    STRONG("Strong"),
    FAIR("Fair"),
    WEAK("Weak"),
    UNKNOWN("—")
}

data class WifiTelemetry(
    val networkType: ActiveNetworkType = ActiveNetworkType.OFFLINE,
    val isConnected: Boolean = false,
    val ssid: String? = null,
    val bssid: String? = null,
    val rssiDbm: Int? = null,
    val frequencyMhz: Int? = null,
    val linkSpeedMbps: Int? = null,
    val rxLinkSpeedMbps: Int? = null,
    val txLinkSpeedMbps: Int? = null,
    val wifiStandardLabel: String? = null,
    val localIp: String? = null,
    val gatewayIp: String? = null,
    val hasLocationPermission: Boolean = false,
    val isLocationHidden: Boolean = false,
    val rssiHistory: List<Int> = emptyList(),
    val lastBssidRoamedFrom: String? = null,
    val roamedTimestampMs: Long? = null,
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    val bandLabel: String
        get() = bandLabelForFrequency(frequencyMhz)

    val channelNumber: Int?
        get() = channelForFrequency(frequencyMhz)

    val signalQuality: SignalQuality
        get() = signalQualityForRssi(rssiDbm)

    val signalPercent: Int
        get() {
            val rssi = rssiDbm ?: return 0
            return ((rssi + 100) * 100 / 60).coerceIn(0, 100)
        }

    val signalBars: Int
        get() = when {
            rssiDbm == null -> 0
            rssiDbm >= -55 -> 4
            rssiDbm >= -67 -> 3
            rssiDbm >= -77 -> 2
            rssiDbm >= -87 -> 1
            else -> 0
        }

    val displayBssid: String?
        get() = bssid?.takeIf { it.isNotBlank() && it != "02:00:00:00:00:00" }?.uppercase()

    val displaySsid: String?
        get() = ssid?.takeIf {
            it.isNotBlank() &&
                !it.equals("<unknown ssid>", ignoreCase = true) &&
                !it.equals("0x", ignoreCase = true)
        }

    val bestLinkSpeedMbps: Int?
        get() = when {
            rxLinkSpeedMbps != null && txLinkSpeedMbps != null && (rxLinkSpeedMbps > 0 || txLinkSpeedMbps > 0) ->
                maxOf(rxLinkSpeedMbps, txLinkSpeedMbps)
            linkSpeedMbps != null && linkSpeedMbps > 0 -> linkSpeedMbps
            else -> null
        }

    companion object {
        fun bandLabelForFrequency(freqMhz: Int?): String = when {
            freqMhz == null || freqMhz <= 0 -> "—"
            freqMhz in 2400..2500 -> "2.4 GHz"
            freqMhz in 4900..5899 -> "5 GHz"
            freqMhz in 5900..7125 -> "6 GHz"
            else -> "${freqMhz} MHz"
        }

        fun channelForFrequency(freqMhz: Int?): Int? {
            if (freqMhz == null || freqMhz <= 0) return null
            return when {
                freqMhz == 2484 -> 14
                freqMhz in 2412..2472 -> (freqMhz - 2407) / 5
                freqMhz in 5170..5825 -> (freqMhz - 5000) / 5
                freqMhz in 5955..7115 -> (freqMhz - 5950) / 5
                else -> null
            }
        }

        fun signalQualityForRssi(rssiDbm: Int?): SignalQuality = when {
            rssiDbm == null -> SignalQuality.UNKNOWN
            rssiDbm >= -58 -> SignalQuality.OPTIMAL
            rssiDbm >= -68 -> SignalQuality.STRONG
            rssiDbm >= -78 -> SignalQuality.FAIR
            else -> SignalQuality.WEAK
        }

        fun standardLabelFromInt(standard: Int): String? = when (standard) {
            ScanResult.WIFI_STANDARD_11BE -> "Wi-Fi 7"
            ScanResult.WIFI_STANDARD_11AX -> "Wi-Fi 6"
            ScanResult.WIFI_STANDARD_11AC -> "Wi-Fi 5"
            ScanResult.WIFI_STANDARD_11N -> "Wi-Fi 4"
            ScanResult.WIFI_STANDARD_LEGACY -> "Legacy"
            else -> null
        }
    }
}
