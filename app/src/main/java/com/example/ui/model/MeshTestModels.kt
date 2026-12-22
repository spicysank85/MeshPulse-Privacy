package com.example.ui.model

import com.example.data.MeshPointEntity
import com.example.data.SpeedTestResultEntity
import com.example.network.MeshDistanceEstimator
import com.example.network.MeshPointDistanceLink
import com.example.network.ObservedRadioReading
import com.example.network.TestMode
import com.example.network.WifiTelemetry
import kotlin.math.roundToInt

enum class MeshTestStage {
    SETUP,
    WALKING,
    SUMMARY
}

enum class MeshTestItemStatus {
    PENDING,
    TESTING,
    COMPLETED,
    SKIPPED,
    ERROR
}

data class MeshTestPointItem(
    val point: MeshPointEntity,
    val status: MeshTestItemStatus = MeshTestItemStatus.PENDING,
    val result: SpeedTestResultEntity? = null,
    val errorMessage: String? = null
)

data class MeshTestSessionState(
    val stage: MeshTestStage = MeshTestStage.SETUP,
    val mode: TestMode = TestMode.QUICK,
    val autoStartOnRoam: Boolean = true,
    val selectedPointIds: Set<Long> = emptySet(),
    val items: List<MeshTestPointItem> = emptyList(),
    val currentIndex: Int = 0,
    val autoStartCountdownSec: Int? = null,
    val startedAtMs: Long = System.currentTimeMillis(),
    val neighborReadingsByPointId: Map<Long, List<ObservedRadioReading>> = emptyMap(),
    val liveReadings: List<ObservedRadioReading> = emptyList()
) {
    val currentItem: MeshTestPointItem?
        get() = items.getOrNull(currentIndex)

    val completedItems: List<MeshTestPointItem>
        get() = items.filter { it.status == MeshTestItemStatus.COMPLETED && it.result != null }

    val completedCount: Int
        get() = completedItems.size

    /**
     * Approximate real-time distance from your current spot to the target mesh point
     * based on the target node's beacon signal strength in Wi-Fi scan results.
     */
    fun liveDistanceToCurrentTarget(): MeshPointDistanceLink? {
        val target = currentItem?.point ?: return null
        val beacon = MeshDistanceEstimator.bestBeaconForPoint(target, liveReadings) ?: return null
        val meters = MeshDistanceEstimator.estimateDistanceMeters(beacon.rssiDbm, beacon.frequencyMhz)
        return MeshPointDistanceLink(
            fromPointId = -1L,
            fromPointName = "You",
            toPointId = target.id,
            toPointName = target.name,
            rssiDbm = beacon.rssiDbm,
            frequencyMhz = beacon.frequencyMhz,
            bandLabel = beacon.bandLabel,
            approxMeters = meters,
            approxFeet = MeshDistanceEstimator.metersToFeet(meters).roundToInt(),
            strengthLabel = MeshDistanceEstimator.classifyLinkStrength(beacon.rssiDbm),
            source = com.example.network.DistanceSource.DIRECT_SCAN
        )
    }
}

enum class MeshHealthGrade(val label: String) {
    EXCELLENT("Excellent"),
    STRONG("Strong"),
    UNEVEN("Uneven"),
    NEEDS_TUNING("Needs Tuning")
}

data class MeshHealthSummary(
    val score: Int,
    val grade: MeshHealthGrade,
    val avgDownloadMbps: Double,
    val avgUploadMbps: Double,
    val consistencyPct: Int,
    val spreadMbps: Double,
    val maxPingMs: Double,
    val avgRssiDbm: Int?,
    val distinctBssidCount: Int,
    val testedCount: Int,
    val fastestItem: MeshTestPointItem,
    val weakestItem: MeshTestPointItem,
    val distanceLinks: List<MeshPointDistanceLink>,
    val recommendation: String
)

fun computeMeshHealthSummary(
    items: List<MeshTestPointItem>,
    neighborReadingsByPointId: Map<Long, List<ObservedRadioReading>> = emptyMap()
): MeshHealthSummary? {
    val completed = items.filter { it.status == MeshTestItemStatus.COMPLETED && it.result != null }
    if (completed.isEmpty()) return null

    val results = completed.mapNotNull { it.result }
    val avgDown = results.map { it.downloadMbps }.average()
    val avgUp = results.map { it.uploadMbps }.average()
    val fastest = completed.maxBy { it.result!!.downloadMbps }
    val weakest = completed.minBy { it.result!!.downloadMbps }
    val maxDown = fastest.result!!.downloadMbps.coerceAtLeast(0.1)
    val minDown = weakest.result!!.downloadMbps.coerceAtLeast(0.0)
    val consistencyPct = ((minDown / maxDown) * 100.0).roundToInt().coerceIn(0, 100)
    val spreadMbps = (maxDown - minDown).coerceAtLeast(0.0)
    val maxPingMs = results.maxOf { it.pingMs }
    val avgPingMs = results.map { it.pingMs }.average()
    val rssiValues = results.mapNotNull { it.rssiDbm }
    val avgRssi = rssiValues.takeIf { it.isNotEmpty() }?.average()?.roundToInt()

    val recordedBssids = results.mapNotNull { it.bssid?.uppercase()?.takeIf { b -> b.isNotBlank() } }
    val distinctBssidCount = recordedBssids.distinct().size

    // Score breakdown: consistency (35) + signal (25) + latency (20) + roaming diversity (20)
    val consistencyScore = (consistencyPct * 0.35).roundToInt().coerceIn(0, 35)
    val signalScore = if (avgRssi != null) {
        (((avgRssi + 88) / 36.0) * 25.0).roundToInt().coerceIn(0, 25)
    } else {
        18
    }
    val latencyScore = when {
        avgPingMs <= 18.0 -> 20
        avgPingMs <= 35.0 -> 16
        avgPingMs <= 60.0 -> 11
        avgPingMs <= 100.0 -> 6
        else -> 2
    }
    val roamScore = when {
        completed.size <= 1 -> 20
        recordedBssids.isEmpty() -> 14
        else -> ((distinctBssidCount.toDouble() / recordedBssids.size.toDouble()) * 20.0).roundToInt().coerceIn(4, 20)
    }

    val totalScore = (consistencyScore + signalScore + latencyScore + roamScore).coerceIn(0, 100)
    val grade = when {
        totalScore >= 82 -> MeshHealthGrade.EXCELLENT
        totalScore >= 65 -> MeshHealthGrade.STRONG
        totalScore >= 45 -> MeshHealthGrade.UNEVEN
        else -> MeshHealthGrade.NEEDS_TUNING
    }

    val recordedRssiByPoint = completed.mapNotNull { item ->
        val r = item.result ?: return@mapNotNull null
        val rssi = r.rssiDbm ?: return@mapNotNull null
        item.point.id to (rssi to r.frequencyMhz)
    }.toMap()

    val distanceLinks = MeshDistanceEstimator.computeWalkDistanceLinks(
        orderedPoints = completed.map { it.point },
        readingsByStandingPoint = neighborReadingsByPointId,
        recordedRssiByPointId = recordedRssiByPoint
    )

    val farthestDirectLink = distanceLinks
        .filter { it.source == com.example.network.DistanceSource.DIRECT_SCAN }
        .maxByOrNull { it.approxMeters }

    val recommendation = when {
        completed.size == 1 ->
            "Test at least one more mesh point to measure whole-home drop-off, distance, and roaming."
        recordedBssids.size >= 2 && distinctBssidCount < recordedBssids.size ->
            "Your phone stayed on the same BSSID across ${recordedBssids.size - distinctBssidCount + 1} tests. Move closer to the satellite node or briefly toggle Wi-Fi so it roams."
        farthestDirectLink != null && farthestDirectLink.rssiDbm < -76 ->
            "${farthestDirectLink.fromPointName} and ${farthestDirectLink.toPointName} look far apart (${MeshDistanceEstimator.formatApproxDistance(farthestDirectLink.approxMeters)}, ${farthestDirectLink.rssiDbm} dBm). Moving them slightly closer can strengthen wireless backhaul."
        minDown < 25.0 || (weakest.result?.rssiDbm != null && weakest.result.rssiDbm < -76) ->
            "${weakest.point.name} is much weaker (${formatMbps(minDown)} Mbps). Try moving that node slightly closer to your main router for stronger backhaul."
        consistencyPct < 60 ->
            "Noticeable speed drop-off (${consistencyPct}% consistency). Check for walls, interference, or 2.4 GHz steering near ${weakest.point.name}."
        maxPingMs > 60.0 ->
            "Speeds are solid, but latency spiked to ${formatMs(maxPingMs)} ms. Wired Ethernet backhaul can help reduce multi-hop lag."
        else ->
            "Balanced mesh coverage across all tested points (${consistencyPct}% consistency, ${distinctBssidCount} distinct BSSIDs)."
    }

    return MeshHealthSummary(
        score = totalScore,
        grade = grade,
        avgDownloadMbps = avgDown,
        avgUploadMbps = avgUp,
        consistencyPct = consistencyPct,
        spreadMbps = spreadMbps,
        maxPingMs = maxPingMs,
        avgRssiDbm = avgRssi,
        distinctBssidCount = distinctBssidCount,
        testedCount = completed.size,
        fastestItem = fastest,
        weakestItem = weakest,
        distanceLinks = distanceLinks,
        recommendation = recommendation
    )
}

fun buildMeshWalkReport(
    summary: MeshHealthSummary,
    items: List<MeshTestPointItem>
): String {
    val sb = StringBuilder()
    sb.appendLine("MeshPulse Guided Mesh Test Report")
    sb.appendLine("Generated: ${formatFullTimestamp(System.currentTimeMillis())}")
    sb.appendLine("Health Score: ${summary.score}/100 (${summary.grade.label})")
    sb.appendLine("Avg Download: ${formatMbps(summary.avgDownloadMbps)} Mbps | Avg Upload: ${formatMbps(summary.avgUploadMbps)} Mbps")
    sb.appendLine("Consistency: ${summary.consistencyPct}% | Spread: ${formatMbps(summary.spreadMbps)} Mbps | Max Ping: ${formatMs(summary.maxPingMs)} ms")
    sb.appendLine("Distinct BSSIDs: ${summary.distinctBssidCount} across ${summary.testedCount} tested points")
    sb.appendLine()
    items.filter { it.result != null }
        .sortedByDescending { it.result?.downloadMbps ?: 0.0 }
        .forEachIndexed { idx, item ->
            val r = item.result!!
            val band = WifiTelemetry.bandLabelForFrequency(r.frequencyMhz)
            val rssi = r.rssiDbm?.let { "$it dBm" } ?: "N/A"
            sb.appendLine(
                "${idx + 1}. ${item.point.name}: Down ${formatMbps(r.downloadMbps)} / Up ${formatMbps(r.uploadMbps)} Mbps · " +
                    "Ping ${formatMs(r.pingMs)} ms · $rssi · $band · ${r.bssid ?: "Hidden"}"
            )
        }
    if (summary.distanceLinks.isNotEmpty()) {
        sb.appendLine()
        sb.appendLine("Estimated Distances Between Points (signal-based):")
        summary.distanceLinks.forEach { link ->
            sb.appendLine(
                "- ${link.fromPointName} ↔ ${link.toPointName}: ${MeshDistanceEstimator.formatApproxDistance(link.approxMeters)} · " +
                    "${link.rssiDbm} dBm (${link.bandLabel}, ${link.source.label})"
            )
        }
    }
    sb.appendLine()
    sb.appendLine("Insight: ${summary.recommendation}")
    return sb.toString()
}
