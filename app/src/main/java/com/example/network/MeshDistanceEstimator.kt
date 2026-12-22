package com.example.network

import com.example.data.MeshPointEntity
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt

enum class DistanceSource(val label: String) {
    DIRECT_SCAN("Direct RF"),
    SIGNAL_DELTA("Signal est.")
}

enum class LinkStrengthLabel(val label: String) {
    EXCELLENT("Close"),
    GOOD("Good"),
    FAIR("Fair"),
    WEAK("Far")
}

/**
 * Snapshot of a real Wi-Fi radio beacon observed while standing at a mesh point.
 */
data class ObservedRadioReading(
    val bssid: String,
    val rssiDbm: Int,
    val frequencyMhz: Int,
    val bandLabel: String,
    val timestampMs: Long = System.currentTimeMillis()
)

/**
 * Estimated physical distance and RF link quality between two mesh points.
 */
data class MeshPointDistanceLink(
    val fromPointId: Long,
    val fromPointName: String,
    val toPointId: Long,
    val toPointName: String,
    val rssiDbm: Int,
    val frequencyMhz: Int?,
    val bandLabel: String,
    val approxMeters: Double,
    val approxFeet: Int,
    val strengthLabel: LinkStrengthLabel,
    val source: DistanceSource
)

object MeshDistanceEstimator {

    /**
     * Typical indoor residential path-loss exponent (drywall, doors, furniture).
     * Pure free space is 2.0; typical homes fall around 2.7 - 3.2.
     */
    const val INDOOR_PATH_LOSS_EXPONENT = 2.8

    /**
     * Reference RSSI (dBm) at 1 meter per frequency band.
     */
    fun referenceRssiAt1m(frequencyMhz: Int?): Double {
        val band = frequencyMhz?.let { WifiTelemetry.bandLabelForFrequency(it) } ?: "5 GHz"
        return when (band) {
            "2.4 GHz" -> -40.0
            "6 GHz" -> -49.0
            else -> -46.0
        }
    }

    /**
     * Estimates indoor distance in meters from measured Wi-Fi RSSI using the
     * log-distance path loss model: d = 10 ^ ((P_1m - RSSI) / (10 * n)).
     */
    fun estimateDistanceMeters(rssiDbm: Int, frequencyMhz: Int? = null): Double {
        val p1m = referenceRssiAt1m(frequencyMhz)
        val exponent = (p1m - rssiDbm.toDouble()) / (10.0 * INDOOR_PATH_LOSS_EXPONENT)
        return 10.0.pow(exponent).coerceIn(0.8, 60.0)
    }

    /**
     * Estimates approximate separation between two nodes when direct cross-node beacons are
     * unavailable, using the absolute difference in measured RSSI values relative to a 1 m baseline.
     */
    fun estimateDistanceFromRssiDelta(rssiA: Int, rssiB: Int, frequencyMhz: Int? = null): Double {
        val delta = abs(rssiA - rssiB).toDouble()
        val p1m = referenceRssiAt1m(frequencyMhz)
        val syntheticRssi = (p1m - delta).roundToInt()
        return estimateDistanceMeters(syntheticRssi, frequencyMhz)
    }

    fun metersToFeet(meters: Double): Double = meters * 3.28084

    fun classifyLinkStrength(rssiDbm: Int): LinkStrengthLabel = when {
        rssiDbm >= -58 -> LinkStrengthLabel.EXCELLENT
        rssiDbm >= -68 -> LinkStrengthLabel.GOOD
        rssiDbm >= -77 -> LinkStrengthLabel.FAIR
        else -> LinkStrengthLabel.WEAK
    }

    fun formatMetersValue(meters: Double): String {
        return if (meters < 10.0) {
            String.format(java.util.Locale.US, "%.1f", meters)
        } else {
            meters.roundToInt().toString()
        }
    }

    fun formatApproxDistance(meters: Double): String {
        val mStr = formatMetersValue(meters)
        val ft = metersToFeet(meters).roundToInt()
        return "~$mStr m ($ft ft)"
    }

    fun formatApproxDistanceShort(meters: Double): String {
        return "~${formatMetersValue(meters)}m"
    }

    /**
     * Picks the best beacon observation representing [target] from a list of radios scanned
     * at another location. Prefers 5 GHz (most representative mesh backhaul band), then strongest RSSI.
     */
    fun bestBeaconForPoint(
        target: MeshPointEntity,
        readings: List<ObservedRadioReading>
    ): ObservedRadioReading? {
        val matching = readings.filter { reading -> target.matchesBssid(reading.bssid) }
        if (matching.isEmpty()) return null
        return matching.maxWithOrNull(
            compareBy<ObservedRadioReading> {
                when (it.bandLabel) {
                    "5 GHz" -> 2
                    "6 GHz" -> 1
                    else -> 0
                }
            }.thenBy { it.rssiDbm }
        )
    }

    /**
     * Computes a direct distance link between [fromPoint] and [toPoint] using real cross-node
     * beacon scans captured while standing at either or both points (symmetrically averaged when
     * both directions exist).
     */
    fun buildDirectLink(
        fromPoint: MeshPointEntity,
        toPoint: MeshPointEntity,
        readingsByStandingPoint: Map<Long, List<ObservedRadioReading>>
    ): MeshPointDistanceLink? {
        if (fromPoint.id == toPoint.id) return null

        val fromSeesTo = readingsByStandingPoint[fromPoint.id]?.let { bestBeaconForPoint(toPoint, it) }
        val toSeesFrom = readingsByStandingPoint[toPoint.id]?.let { bestBeaconForPoint(fromPoint, it) }

        val samples = listOfNotNull(fromSeesTo, toSeesFrom)
        if (samples.isEmpty()) return null

        val avgRssi = samples.map { it.rssiDbm }.average().roundToInt()
        val representative = samples.firstOrNull { it.bandLabel == "5 GHz" } ?: samples.maxBy { it.rssiDbm }
        val meters = samples.map { estimateDistanceMeters(it.rssiDbm, it.frequencyMhz) }.average()

        return MeshPointDistanceLink(
            fromPointId = fromPoint.id,
            fromPointName = fromPoint.name,
            toPointId = toPoint.id,
            toPointName = toPoint.name,
            rssiDbm = avgRssi,
            frequencyMhz = representative.frequencyMhz,
            bandLabel = representative.bandLabel,
            approxMeters = meters,
            approxFeet = metersToFeet(meters).roundToInt(),
            strengthLabel = classifyLinkStrength(avgRssi),
            source = DistanceSource.DIRECT_SCAN
        )
    }

    /**
     * Computes estimated links between consecutive tested points (or hub-to-node links) from
     * direct RF scans first, falling back to RSSI strength delta between points when scan
     * beacons are unavailable.
     */
    fun computeWalkDistanceLinks(
        orderedPoints: List<MeshPointEntity>,
        readingsByStandingPoint: Map<Long, List<ObservedRadioReading>>,
        recordedRssiByPointId: Map<Long, Pair<Int, Int?>>
    ): List<MeshPointDistanceLink> {
        if (orderedPoints.size < 2) return emptyList()

        val links = mutableListOf<MeshPointDistanceLink>()
        for (i in 0 until orderedPoints.size - 1) {
            val a = orderedPoints[i]
            val b = orderedPoints[i + 1]
            val direct = buildDirectLink(a, b, readingsByStandingPoint)
            if (direct != null) {
                links.add(direct)
            } else {
                val rssiA = recordedRssiByPointId[a.id]
                val rssiB = recordedRssiByPointId[b.id]
                if (rssiA != null && rssiB != null) {
                    val freq = rssiB.second ?: rssiA.second
                    val deltaMeters = estimateDistanceFromRssiDelta(rssiA.first, rssiB.first, freq)
                    val weakerRssi = minOf(rssiA.first, rssiB.first)
                    links.add(
                        MeshPointDistanceLink(
                            fromPointId = a.id,
                            fromPointName = a.name,
                            toPointId = b.id,
                            toPointName = b.name,
                            rssiDbm = weakerRssi,
                            frequencyMhz = freq,
                            bandLabel = freq?.let { WifiTelemetry.bandLabelForFrequency(it) } ?: "5 GHz",
                            approxMeters = deltaMeters,
                            approxFeet = metersToFeet(deltaMeters).roundToInt(),
                            strengthLabel = classifyLinkStrength(weakerRssi),
                            source = DistanceSource.SIGNAL_DELTA
                        )
                    )
                }
            }
        }
        return links
    }

    /**
     * Computes approximate distance links from [hub] to every other saved mesh point using
     * live cached Wi-Fi scan results (preferring cross-node scans taken while standing at a
     * known point, or current scan readings when standing near [hub]).
     */
    fun computeHubDistanceLinks(
        hub: MeshPointEntity,
        points: List<MeshPointEntity>,
        readingsByStandingPoint: Map<Long, List<ObservedRadioReading>>,
        liveScanReadings: List<ObservedRadioReading> = emptyList(),
        connectedPointId: Long? = null
    ): Map<Long, MeshPointDistanceLink> {
        val result = mutableMapOf<Long, MeshPointDistanceLink>()
        for (target in points) {
            if (target.id == hub.id) continue
            val direct = buildDirectLink(hub, target, readingsByStandingPoint)
            if (direct != null) {
                result[target.id] = direct
                continue
            }
            // If standing at hub (or target), compute directly from live passive scan cache
            if (connectedPointId == hub.id) {
                val beacon = bestBeaconForPoint(target, liveScanReadings)
                if (beacon != null) {
                    val m = estimateDistanceMeters(beacon.rssiDbm, beacon.frequencyMhz)
                    result[target.id] = MeshPointDistanceLink(
                        fromPointId = hub.id,
                        fromPointName = hub.name,
                        toPointId = target.id,
                        toPointName = target.name,
                        rssiDbm = beacon.rssiDbm,
                        frequencyMhz = beacon.frequencyMhz,
                        bandLabel = beacon.bandLabel,
                        approxMeters = m,
                        approxFeet = metersToFeet(m).roundToInt(),
                        strengthLabel = classifyLinkStrength(beacon.rssiDbm),
                        source = DistanceSource.DIRECT_SCAN
                    )
                }
            } else if (connectedPointId == target.id) {
                val beacon = bestBeaconForPoint(hub, liveScanReadings)
                if (beacon != null) {
                    val m = estimateDistanceMeters(beacon.rssiDbm, beacon.frequencyMhz)
                    result[target.id] = MeshPointDistanceLink(
                        fromPointId = hub.id,
                        fromPointName = hub.name,
                        toPointId = target.id,
                        toPointName = target.name,
                        rssiDbm = beacon.rssiDbm,
                        frequencyMhz = beacon.frequencyMhz,
                        bandLabel = beacon.bandLabel,
                        approxMeters = m,
                        approxFeet = metersToFeet(m).roundToInt(),
                        strengthLabel = classifyLinkStrength(beacon.rssiDbm),
                        source = DistanceSource.DIRECT_SCAN
                    )
                }
            }
        }
        return result
    }
}
