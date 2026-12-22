package com.example

import com.example.data.MeshPointEntity
import com.example.data.SpeedTestResultEntity
import com.example.network.DistanceSource
import com.example.network.LinkStrengthLabel
import com.example.network.MeshDistanceEstimator
import com.example.network.ObservedRadioReading
import com.example.ui.model.MeshHealthGrade
import com.example.ui.model.MeshTestItemStatus
import com.example.ui.model.MeshTestPointItem
import com.example.ui.model.buildMeshWalkReport
import com.example.ui.model.computeMeshHealthSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MeshHealthSummaryTest {

    private fun point(id: Long, name: String, bssid: String): MeshPointEntity = MeshPointEntity(
        id = id,
        name = name,
        floorLabel = "Main",
        role = if (id == 1L) "PRIMARY" else "NODE",
        iconKey = "ROUTER",
        bssidHint = bssid,
        allBssids = bssid
    )

    private fun result(
        pointId: Long,
        name: String,
        bssid: String,
        downMbps: Double,
        upMbps: Double = downMbps * 0.5,
        pingMs: Double = 14.0,
        rssiDbm: Int = -54,
        freqMhz: Int = 5200
    ): SpeedTestResultEntity = SpeedTestResultEntity(
        id = pointId,
        meshPointId = pointId,
        meshPointNameSnapshot = name,
        downloadMbps = downMbps,
        uploadMbps = upMbps,
        pingMs = pingMs,
        jitterMs = 2.0,
        packetLossPct = 0.0,
        rssiDbm = rssiDbm,
        frequencyMhz = freqMhz,
        linkSpeedMbps = 866,
        wifiStandard = "Wi-Fi 6",
        ssid = "HomeMesh",
        bssid = bssid,
        localIp = "192.168.86.25",
        gatewayIp = "192.168.86.1",
        networkType = "Wi-Fi",
        testMode = "Quick · Mesh",
        timestampMs = 1_700_000_000_000L
    )

    @Test
    fun `empty items returns null summary`() {
        assertNull(computeMeshHealthSummary(emptyList()))
    }

    @Test
    fun `distance estimator produces realistic indoor ranges and clamps bounds`() {
        val near5 = MeshDistanceEstimator.estimateDistanceMeters(-46, 5200)
        assertEquals(1.0, near5, 0.05)

        val mid5 = MeshDistanceEstimator.estimateDistanceMeters(-65, 5200)
        assertTrue("Expected mid 5GHz ~4.8m, got $mid5", mid5 in 4.0..5.6)

        val far5 = MeshDistanceEstimator.estimateDistanceMeters(-78, 5200)
        assertTrue("Expected far 5GHz ~13.9m, got $far5", far5 in 12.0..16.0)

        val clampedNear = MeshDistanceEstimator.estimateDistanceMeters(-15, 5200)
        val clampedFar = MeshDistanceEstimator.estimateDistanceMeters(-110, 5200)
        assertEquals(0.8, clampedNear, 0.01)
        assertEquals(60.0, clampedFar, 0.01)

        // 2.4 GHz propagates farther than 5 GHz at the same RSSI
        val dist24 = MeshDistanceEstimator.estimateDistanceMeters(-65, 2437)
        assertTrue("2.4 GHz should estimate farther than 5 GHz at same RSSI", dist24 > mid5)
    }

    @Test
    fun `direct symmetric scan readings produce averaged direct distance link`() {
        val p1 = point(1, "Living Room", "AA:BB:CC:00:00:01")
        val p2 = point(2, "Office", "AA:BB:CC:00:00:02")

        val readings = mapOf(
            1L to listOf(
                ObservedRadioReading("AA:BB:CC:00:00:02", -66, 5200, "5 GHz"),
                ObservedRadioReading("AA:BB:CC:00:00:02", -58, 2437, "2.4 GHz")
            ),
            2L to listOf(
                ObservedRadioReading("AA:BB:CC:00:00:01", -68, 5200, "5 GHz")
            )
        )

        val link = MeshDistanceEstimator.buildDirectLink(p1, p2, readings)
        assertNotNull(link)
        assertEquals(DistanceSource.DIRECT_SCAN, link!!.source)
        assertEquals(-67, link.rssiDbm)
        assertEquals("5 GHz", link.bandLabel)
        assertEquals(LinkStrengthLabel.GOOD, link.strengthLabel)
        assertTrue(link.approxMeters in 4.5..7.0)
    }

    @Test
    fun `balanced four-node mesh yields excellent score and includes distances in report`() {
        val items = listOf(
            MeshTestPointItem(point(1, "Main", "AA:11:22:33:44:01"), MeshTestItemStatus.COMPLETED, result(1, "Main", "AA:11:22:33:44:01", 420.0)),
            MeshTestPointItem(point(2, "Living", "AA:11:22:33:44:02"), MeshTestItemStatus.COMPLETED, result(2, "Living", "AA:11:22:33:44:02", 390.0)),
            MeshTestPointItem(point(3, "Office", "AA:11:22:33:44:03"), MeshTestItemStatus.COMPLETED, result(3, "Office", "AA:11:22:33:44:03", 380.0)),
            MeshTestPointItem(point(4, "Bedroom", "AA:11:22:33:44:04"), MeshTestItemStatus.COMPLETED, result(4, "Bedroom", "AA:11:22:33:44:04", 360.0))
        )
        val readings = mapOf(
            1L to listOf(ObservedRadioReading("AA:11:22:33:44:02", -62, 5200, "5 GHz")),
            2L to listOf(ObservedRadioReading("AA:11:22:33:44:03", -66, 5200, "5 GHz")),
            3L to listOf(ObservedRadioReading("AA:11:22:33:44:04", -69, 5200, "5 GHz"))
        )

        val summary = computeMeshHealthSummary(items, readings)
        assertNotNull(summary)
        assertEquals(MeshHealthGrade.EXCELLENT, summary!!.grade)
        assertEquals(4, summary.distinctBssidCount)
        assertEquals(3, summary.distanceLinks.size)
        assertTrue(summary.distanceLinks.all { it.source == DistanceSource.DIRECT_SCAN })

        val report = buildMeshWalkReport(summary, items)
        assertTrue(report.contains("Estimated Distances Between Points"))
        assertTrue(report.contains("Main ↔ Living"))
    }

    @Test
    fun `sticky bssid triggers roaming recommendation`() {
        val sameBssid = "AA:11:22:33:44:01"
        val items = listOf(
            MeshTestPointItem(point(1, "Main", sameBssid), MeshTestItemStatus.COMPLETED, result(1, "Main", sameBssid, 400.0)),
            MeshTestPointItem(point(2, "Upstairs", "AA:11:22:33:44:02"), MeshTestItemStatus.COMPLETED, result(2, "Upstairs", sameBssid, 280.0))
        )
        val summary = computeMeshHealthSummary(items)
        assertNotNull(summary)
        assertTrue(summary!!.recommendation.contains("same BSSID"))
    }

    @Test
    fun `far apart direct link triggers node spacing insight`() {
        val items = listOf(
            MeshTestPointItem(point(1, "Main", "AA:11:22:33:44:01"), MeshTestItemStatus.COMPLETED, result(1, "Main", "AA:11:22:33:44:01", 350.0, rssiDbm = -50)),
            MeshTestPointItem(point(2, "Garage", "AA:11:22:33:44:02"), MeshTestItemStatus.COMPLETED, result(2, "Garage", "AA:11:22:33:44:02", 250.0, rssiDbm = -58))
        )
        val readings = mapOf(
            1L to listOf(ObservedRadioReading("AA:11:22:33:44:02", -81, 5200, "5 GHz"))
        )
        val summary = computeMeshHealthSummary(items, readings)
        assertNotNull(summary)
        assertTrue(summary!!.recommendation.contains("far apart"))
    }

    @Test
    fun `dead zone triggers weaker node placement tip`() {
        val items = listOf(
            MeshTestPointItem(point(1, "Main", "AA:11:22:33:44:01"), MeshTestItemStatus.COMPLETED, result(1, "Main", "AA:11:22:33:44:01", 400.0, rssiDbm = -50)),
            MeshTestPointItem(point(2, "Basement", "AA:11:22:33:44:02"), MeshTestItemStatus.COMPLETED, result(2, "Basement", "AA:11:22:33:44:02", 18.0, rssiDbm = -82))
        )
        val summary = computeMeshHealthSummary(items)
        assertNotNull(summary)
        assertTrue(summary!!.recommendation.contains("Basement"))
    }
}
