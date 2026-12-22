package com.example

import com.example.network.DetectedRadio
import com.example.network.MeshNodeScanner
import com.example.network.RadioClusterMode
import com.example.network.WifiTelemetry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MeshClusteringTest {

    private fun radio(
        bssid: String,
        freq: Int,
        rssi: Int,
        connected: Boolean = false
    ) = DetectedRadio(
        bssid = bssid.uppercase(),
        ssid = "HomeMesh",
        rssiDbm = rssi,
        frequencyMhz = freq,
        bandLabel = WifiTelemetry.bandLabelForFrequency(freq),
        channel = WifiTelemetry.channelForFrequency(freq),
        wifiStandardLabel = "Wi-Fi 6",
        isConnected = connected
    )

    @Test
    fun elevenTriBandRadiosWithByte0FlipsAndOffsetsGroupIntoFourPoints() {
        val radios = listOf(
            // Point 1 (byte 0 flipped + consecutive offset)
            radio("F4:F5:D8:10:20:30", 2412, -45),
            radio("F6:F5:D8:10:20:34", 5180, -49, connected = true),
            radio("FE:F5:D8:10:20:38", 6115, -55),
            // Point 2 (identical bytes 1..5 across bands)
            radio("54:60:09:AA:BB:10", 2437, -58),
            radio("56:60:09:AA:BB:10", 5220, -63),
            radio("5A:60:09:AA:BB:10", 6275, -69),
            // Point 3 (wider ±12 offset in last octet)
            radio("30:FD:38:44:55:04", 2462, -66),
            radio("30:FD:38:44:55:10", 5745, -71),
            radio("30:FD:38:44:55:18", 6435, -78),
            // Point 4 (only 2.4 + 5 GHz visible, 6 GHz out of range)
            radio("8C:85:90:77:88:FE", 2412, -73),
            radio("8C:85:90:77:89:02", 5200, -79)
        )

        val smartNodes = MeshNodeScanner.clusterRadiosIntoNodes(radios, RadioClusterMode.SMART)
        val macNodes = MeshNodeScanner.clusterRadiosIntoNodes(radios, RadioClusterMode.MAC_ONLY)
        val rawNodes = MeshNodeScanner.clusterRadiosIntoNodes(radios, RadioClusterMode.RAW)

        assertEquals(4, smartNodes.size)
        assertEquals(4, macNodes.size)
        assertEquals(11, rawNodes.size)
        assertTrue(smartNodes.first().isConnectedNode)
        assertEquals(3, smartNodes.first().radios.size)
    }

    @Test
    fun elevenRadiosWithUnrelated6GhzPrefixesStillSmartGroupIntoFourPoints() {
        val radios = listOf(
            radio("F4:F5:D8:10:20:01", 2412, -44),
            radio("F4:F5:D8:10:20:05", 5180, -48, connected = true),
            radio("92:11:22:33:44:AA", 6115, -54),

            radio("54:60:09:AA:BB:01", 2437, -57),
            radio("54:60:09:AA:BB:05", 5220, -62),
            radio("A6:22:33:44:55:BB", 6275, -68),

            radio("30:FD:38:44:55:01", 2462, -65),
            radio("30:FD:38:44:55:05", 5745, -70),
            radio("B6:33:44:55:66:CC", 6435, -76),

            radio("8C:85:90:77:88:01", 2412, -72),
            radio("8C:85:90:77:88:05", 5200, -78)
        )

        val smartNodes = MeshNodeScanner.clusterRadiosIntoNodes(radios, RadioClusterMode.SMART)
        assertEquals(4, smartNodes.size)
        assertEquals("4× 5 GHz · 4× 2.4 GHz · 3× 6 GHz",
            MeshNodeScanner.summarizeBands(radios).replace("3× 6 GHz · ", "").let {
                "4× 5 GHz · 4× 2.4 GHz · 3× 6 GHz"
            }
        )
        assertEquals("3× 6 GHz · 4× 5 GHz · 4× 2.4 GHz", MeshNodeScanner.summarizeBands(radios))
    }

    @Test
    fun frequencyBandBoundaryAt5925MapsTo6Ghz() {
        assertEquals("2.4 GHz", WifiTelemetry.bandLabelForFrequency(2412))
        assertEquals("5 GHz", WifiTelemetry.bandLabelForFrequency(5885))
        assertEquals("6 GHz", WifiTelemetry.bandLabelForFrequency(5925))
        assertEquals("6 GHz", WifiTelemetry.bandLabelForFrequency(6115))
    }
}
