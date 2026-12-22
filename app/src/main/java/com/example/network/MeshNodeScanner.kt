package com.example.network

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.wifi.ScanResult
import android.net.wifi.WifiManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.math.abs

data class DetectedRadio(
    val bssid: String,
    val ssid: String,
    val rssiDbm: Int,
    val frequencyMhz: Int,
    val bandLabel: String,
    val channel: Int?,
    val wifiStandardLabel: String?,
    val isConnected: Boolean
)

data class DetectedMeshNode(
    val clusterKey: String,
    val suggestedName: String,
    val ssid: String,
    val primaryBssid: String,
    val radios: List<DetectedRadio>,
    val strongestRssiDbm: Int,
    val isConnectedNode: Boolean,
    val matchedExistingPointId: Long? = null,
    val matchedExistingPointName: String? = null
) {
    val allBssids: List<String>
        get() = radios.map { it.bssid }.distinct()

    val bandLabels: List<String>
        get() = radios.map { it.bandLabel }
            .distinct()
            .sortedBy { bandSortOrder(it) }

    val primaryRadio: DetectedRadio
        get() = radios.firstOrNull { it.isConnected }
            ?: radios.maxWithOrNull(
                compareBy<DetectedRadio> { it.rssiDbm }
                    .thenByDescending { bandSortOrder(it.bandLabel) }
            )
            ?: radios.first()

    val wifiStandardLabel: String?
        get() = radios.mapNotNull { it.wifiStandardLabel }
            .maxByOrNull { standardRank(it) }

    val isVendorGoogleHint: Boolean
        get() = detectMeshBrandPrefix(primaryBssid) == "Wifi Pro"

    private fun bandSortOrder(band: String): Int = when (band) {
        "6 GHz" -> 0
        "5 GHz" -> 1
        "2.4 GHz" -> 2
        else -> 3
    }

    private fun standardRank(label: String): Int = when (label) {
        "Wi-Fi 7" -> 5
        "Wi-Fi 6" -> 4
        "Wi-Fi 5" -> 3
        "Wi-Fi 4" -> 2
        else -> 1
    }
}

sealed interface MeshScanResult {
    data class Success(
        val targetSsid: String?,
        val availableSsids: List<String>,
        val radiosForTargetSsid: List<DetectedRadio>,
        val isFreshScan: Boolean,
        val wasThrottled: Boolean,
        val scannedAtMs: Long
    ) : MeshScanResult

    data object PermissionMissing : MeshScanResult
    data object LocationServicesOff : MeshScanResult
    data class Error(val message: String) : MeshScanResult
}

enum class RadioClusterMode(val label: String) {
    SMART("Smart"),
    MAC_ONLY("MAC"),
    RAW("Raw")
}

/**
 * Scans real nearby Wi-Fi BSSIDs via Android WifiManager and clusters multi-band radios
 * (2.4 / 5 / 6 GHz) belonging to the same physical mesh point (e.g. Google Nest Wifi Pro).
 */
class MeshNodeScanner(private val context: Context) {

    @Suppress("DEPRECATION")
    private val wifiManager =
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager

    private val locationManager =
        context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    fun hasScanPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun isLocationEnabled(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            locationManager.isLocationEnabled
        } else {
            @Suppress("DEPRECATION")
            locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }
    }

    /**
     * Reads Android's cached Wi-Fi scan results without triggering an active scan (zero throttling).
     * Used during Guided Mesh Test and on the Mesh Map to estimate approximate distances between nodes.
     */
    @SuppressLint("MissingPermission")
    fun readCachedRadioReadings(filterSsid: String? = null): List<ObservedRadioReading> {
        if (!hasScanPermission() || !isLocationEnabled()) return emptyList()
        val rawResults = try {
            wifiManager.scanResults.orEmpty()
        } catch (_: SecurityException) {
            return emptyList()
        } catch (_: Exception) {
            return emptyList()
        }
        val now = System.currentTimeMillis()
        return rawResults.mapNotNull { sr ->
            val bssid = sr.BSSID?.trim()?.takeIf {
                it.isNotBlank() && it != "02:00:00:00:00:00"
            }?.uppercase() ?: return@mapNotNull null
            if (!filterSsid.isNullOrBlank()) {
                val ssid = extractSsid(sr)
                if (ssid == null || ssid != filterSsid) return@mapNotNull null
            }
            ObservedRadioReading(
                bssid = bssid,
                rssiDbm = sr.level,
                frequencyMhz = sr.frequency,
                bandLabel = WifiTelemetry.bandLabelForFrequency(sr.frequency),
                timestampMs = now
            )
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun scanForMeshNodes(
        preferredSsid: String?,
        connectedBssid: String?
    ): MeshScanResult {
        if (!hasScanPermission()) return MeshScanResult.PermissionMissing
        if (!isLocationEnabled()) return MeshScanResult.LocationServicesOff

        // Trigger active OS scan with safe timeout; Android may throttle foreground scans
        var isFresh = false
        var wasThrottled = false
        try {
            val scanStarted = runCatching {
                @Suppress("DEPRECATION")
                wifiManager.startScan()
            }.getOrDefault(false)

            if (scanStarted) {
                isFresh = withTimeoutOrNull(4_500L) {
                    awaitScanResultsBroadcast()
                } ?: false
            } else {
                wasThrottled = true
            }
        } catch (_: SecurityException) {
            return MeshScanResult.PermissionMissing
        }

        val rawResults = try {
            wifiManager.scanResults.orEmpty()
        } catch (_: SecurityException) {
            return MeshScanResult.PermissionMissing
        } catch (e: Exception) {
            return MeshScanResult.Error(e.message ?: "Unable to read Wi-Fi scan results.")
        }

        val cleanConnectedBssid = connectedBssid?.trim()?.uppercase()

        val allRadios = rawResults.mapNotNull { sr ->
            val ssid = extractSsid(sr)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val bssid = sr.BSSID?.trim()?.takeIf {
                it.isNotBlank() && it != "02:00:00:00:00:00"
            }?.uppercase() ?: return@mapNotNull null

            val freq = sr.frequency
            val std = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                WifiTelemetry.standardLabelFromInt(sr.wifiStandard)
            } else null

            DetectedRadio(
                bssid = bssid,
                ssid = ssid,
                rssiDbm = sr.level,
                frequencyMhz = freq,
                bandLabel = WifiTelemetry.bandLabelForFrequency(freq),
                channel = WifiTelemetry.channelForFrequency(freq),
                wifiStandardLabel = std,
                isConnected = cleanConnectedBssid != null && bssid == cleanConnectedBssid
            )
        }

        // Order SSIDs by connected/preferred first, then radio count descending
        val availableSsids = allRadios
            .groupBy { it.ssid }
            .entries
            .sortedWith(
                compareByDescending<Map.Entry<String, List<DetectedRadio>>> {
                    preferredSsid != null && it.key.equals(preferredSsid, ignoreCase = false)
                }.thenByDescending { it.value.size }
                    .thenBy { it.key.lowercase() }
            )
            .map { it.key }

        val targetSsid = when {
            !preferredSsid.isNullOrBlank() && availableSsids.contains(preferredSsid) -> preferredSsid
            !preferredSsid.isNullOrBlank() && availableSsids.isEmpty() -> preferredSsid
            else -> availableSsids.firstOrNull()
        }

        val targetRadios = if (targetSsid != null) {
            allRadios
                .filter { it.ssid == targetSsid }
                .distinctBy { it.bssid }
                .sortedWith(
                    compareByDescending<DetectedRadio> { it.isConnected }
                        .thenByDescending { it.rssiDbm }
                )
        } else {
            emptyList()
        }

        return MeshScanResult.Success(
            targetSsid = targetSsid,
            availableSsids = availableSsids,
            radiosForTargetSsid = targetRadios,
            isFreshScan = isFresh,
            wasThrottled = wasThrottled || !isFresh,
            scannedAtMs = System.currentTimeMillis()
        )
    }

    private suspend fun awaitScanResultsBroadcast(): Boolean =
        suspendCancellableCoroutine { continuation ->
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    val updated = intent?.getBooleanExtra(WifiManager.EXTRA_RESULTS_UPDATED, false) ?: false
                    runCatching { context.unregisterReceiver(this) }
                    if (continuation.isActive) {
                        continuation.resume(updated)
                    }
                }
            }
            val filter = IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION)
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
                } else {
                    context.registerReceiver(receiver, filter)
                }
            }.onFailure {
                if (continuation.isActive) continuation.resume(false)
                return@suspendCancellableCoroutine
            }

            continuation.invokeOnCancellation {
                runCatching { context.unregisterReceiver(receiver) }
            }
        }

    private fun extractSsid(sr: ScanResult): String? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            sr.wifiSsid?.toString()?.trim('"')?.takeIf {
                it.isNotBlank() && !it.equals("<unknown ssid>", ignoreCase = true)
            }
        } else {
            @Suppress("DEPRECATION")
            sr.SSID?.trim('"')?.takeIf {
                it.isNotBlank() && !it.equals("<unknown ssid>", ignoreCase = true)
            }
        }
    }

    companion object {
        /**
         * Summarizes how many radios were detected per band (e.g. "4× 5 GHz · 4× 2.4 GHz · 3× 6 GHz").
         */
        fun summarizeBands(radios: List<DetectedRadio>): String {
            if (radios.isEmpty()) return ""
            val order = listOf("6 GHz", "5 GHz", "2.4 GHz")
            val counts = radios.groupingBy { it.bandLabel }.eachCount()
            return order.mapNotNull { band ->
                counts[band]?.let { count -> "${count}× $band" }
            }.joinToString(" · ").ifEmpty {
                counts.entries.joinToString(" · ") { "${it.value}× ${it.key}" }
            }
        }

        /**
         * Clusters visible radios on the same SSID into physical mesh points.
         * Never merges two radios sharing the exact same frequency band.
         *
         * - RAW: every BSSID is its own entry.
         * - MAC_ONLY: greedy minimum-distance MAC clustering (covers LAA bit flips, identical bytes 1..5 / 2..5,
         *   and 48-bit contiguous offsets up to ±32 including byte-4 rollover).
         * - SMART: runs MAC_ONLY first, then pairs remaining orphan single-band radios into the busiest band's
         *   anchor nodes (e.g. 4× 5 GHz + 4× 2.4 GHz + 3× 6 GHz -> exactly 4 physical points) using closest
         *   RSSI after typical band path-loss compensation.
         */
        fun clusterRadiosIntoNodes(
            radios: List<DetectedRadio>,
            clusterMode: RadioClusterMode,
            labelPrefix: String = "Mesh Point"
        ): List<DetectedMeshNode> {
            if (radios.isEmpty()) return emptyList()

            val groups: MutableList<MutableList<DetectedRadio>> = when (clusterMode) {
                RadioClusterMode.RAW -> radios.map { mutableListOf(it) }.toMutableList()
                RadioClusterMode.MAC_ONLY -> clusterByMacDistance(radios)
                RadioClusterMode.SMART -> {
                    val macClusters = clusterByMacDistance(radios)
                    val maxPerBand = radios.groupingBy { it.bandLabel }.eachCount().values.maxOrNull() ?: 1
                    // Only run Stage 2 anchor pairing when clustering left more groups than the true physical count
                    if (macClusters.size > maxPerBand) {
                        pairOrphanClustersToAnchors(macClusters, maxPerBand)
                    } else {
                        macClusters
                    }
                }
            }

            // Order connected node first, then strongest signal descending
            val orderedGroups = groups.sortedWith(
                compareByDescending<List<DetectedRadio>> { g -> g.any { it.isConnected } }
                    .thenByDescending { g -> g.maxOf { it.rssiDbm } }
            )

            return orderedGroups.mapIndexed { idx, groupRadios ->
                val isConnected = groupRadios.any { it.isConnected }
                val primary = groupRadios.firstOrNull { it.isConnected }
                    ?: groupRadios.maxBy { it.rssiDbm }
                val strongestRssi = groupRadios.maxOf { it.rssiDbm }
                val nameSuffix = if (isConnected) " (Main)" else ""
                val bandTag = if (clusterMode == RadioClusterMode.RAW) " · ${primary.bandLabel}" else ""
                val prefix = groupRadios
                    .firstNotNullOfOrNull { detectMeshBrandPrefix(it.bssid) }
                    ?: labelPrefix
                DetectedMeshNode(
                    clusterKey = groupRadios.map { it.bssid }.sorted().joinToString("|"),
                    suggestedName = "$prefix ${idx + 1}$bandTag$nameSuffix",
                    ssid = primary.ssid,
                    primaryBssid = primary.bssid,
                    radios = groupRadios.sortedBy { bandSortOrderStatic(it.bandLabel) },
                    strongestRssiDbm = strongestRssi,
                    isConnectedNode = isConnected
                )
            }
        }

        private data class ClusterPair(val idxA: Int, val idxB: Int, val distance: Long)

        /**
         * Agglomerative minimum-distance MAC clustering across distinct frequency bands.
         */
        private fun clusterByMacDistance(radios: List<DetectedRadio>): MutableList<MutableList<DetectedRadio>> {
            val clusters = radios.map { mutableListOf(it) }.toMutableList()
            while (true) {
                var bestPair: ClusterPair? = null
                for (i in 0 until clusters.size) {
                    val bandsI = clusters[i].map { it.bandLabel }.toSet()
                    for (j in i + 1 until clusters.size) {
                        val bandsJ = clusters[j].map { it.bandLabel }.toSet()
                        // Never merge two clusters sharing the same frequency band
                        if (bandsI.any { it in bandsJ }) continue

                        var minDist = Long.MAX_VALUE
                        for (ra in clusters[i]) {
                            for (rb in clusters[j]) {
                                val d = computeMacClusterDistance(ra.bssid, rb.bssid)
                                if (d != null && d < minDist) {
                                    minDist = d
                                }
                            }
                        }
                        if (minDist != Long.MAX_VALUE && (bestPair == null || minDist < bestPair.distance)) {
                            bestPair = ClusterPair(i, j, minDist)
                        }
                    }
                }
                val pair = bestPair ?: break
                clusters[pair.idxA].addAll(clusters[pair.idxB])
                clusters.removeAt(pair.idxB)
            }
            return clusters
        }

        /**
         * Pairs unmerged single-band orphan clusters (e.g., Nest Wifi Pro 6 GHz radios using separate
         * locally-administered prefixes) into the [anchorCount] physical anchor clusters missing that band.
         * Uses closest MAC distance first, then closest band-compensated RSSI.
         */
        private fun pairOrphanClustersToAnchors(
            clusters: MutableList<MutableList<DetectedRadio>>,
            anchorCount: Int
        ): MutableList<MutableList<DetectedRadio>> {
            // Select the largest/strongest clusters as anchors (preferring 5 GHz & connected nodes)
            val sorted = clusters.sortedWith(
                compareByDescending<MutableList<DetectedRadio>> { it.size }
                    .thenByDescending { c -> c.any { it.isConnected } }
                    .thenByDescending { c -> c.any { it.bandLabel == "5 GHz" } }
                    .thenByDescending { c -> c.maxOf { it.rssiDbm } }
            )
            val anchors = sorted.take(anchorCount).toMutableList()
            val orphans = sorted.drop(anchorCount)

            // Pair strongest orphans first so matching is stable across scans
            val sortedOrphans = orphans.sortedByDescending { c -> c.maxOf { it.rssiDbm } }
            for (orphan in sortedOrphans) {
                val orphanBands = orphan.map { it.bandLabel }.toSet()
                val candidates = anchors.filter { anchor ->
                    anchor.none { it.bandLabel in orphanBands }
                }
                if (candidates.isEmpty()) {
                    anchors.add(orphan)
                    continue
                }

                // Prefer closest loose MAC match (last 3 bytes), else closest path-loss-compensated RSSI
                val orphanRssiNorm = orphan.map { normalizedRssiFor5Ghz(it) }.average()
                val bestAnchor = candidates.minByOrNull { anchor ->
                    val looseMacDiff = anchor.minOf { a ->
                        orphan.minOf { b -> looseSuffixMacDiff(a.bssid, b.bssid) }
                    }
                    val anchorRssiNorm = anchor.map { normalizedRssiFor5Ghz(it) }.average()
                    val rssiDiff = abs(anchorRssiNorm - orphanRssiNorm)
                    if (looseMacDiff <= 255L) {
                        looseMacDiff.toDouble() * 0.1 + rssiDiff
                    } else {
                        1000.0 + rssiDiff
                    }
                }
                bestAnchor?.addAll(orphan) ?: anchors.add(orphan)
            }
            return anchors
        }

        /**
         * Adjusts RSSI relative to 5 GHz baseline (2.4 GHz penetrates ~5 dB better; 6 GHz ~6 dB lower).
         */
        private fun normalizedRssiFor5Ghz(radio: DetectedRadio): Double = when (radio.bandLabel) {
            "2.4 GHz" -> radio.rssiDbm - 5.0
            "6 GHz" -> radio.rssiDbm + 6.0
            else -> radio.rssiDbm.toDouble()
        }

        /**
         * Returns a merge distance score if two BSSIDs likely belong to the same physical mesh hardware,
         * or null if unrelated.
         */
        private fun computeMacClusterDistance(bssidA: String, bssidB: String): Long? {
            val a = parseMacBytes(bssidA) ?: return null
            val b = parseMacBytes(bssidB) ?: return null
            if (a.size != 6 || b.size != 6) return null

            // Rule 1: Exact same bytes 1..5 regardless of byte 0 (virtual BSSIDs / LAA flips)
            val sameBytes1To5 = a[1] == b[1] && a[2] == b[2] && a[3] == b[3] && a[4] == b[4] && a[5] == b[5]
            if (sameBytes1To5) return 0L

            // Rule 2: Identical last 4 bytes (bytes 2..5) — ~1 in 4 billion collision chance
            val sameBytes2To5 = a[2] == b[2] && a[3] == b[3] && a[4] == b[4] && a[5] == b[5]
            if (sameBytes2To5) return 1L

            // Rule 3: Normalized 48-bit integer distance (clearing LAA bit 0x02 on byte 0) <= 32
            // Handles consecutive offsets (:04, :08, :0C, :10) AND byte-4 rollover (FE -> 02)
            val normA = macToNormalizedLong(a)
            val normB = macToNormalizedLong(b)
            val diff = abs(normA - normB)
            if (diff <= 32L) return 2L + diff

            // Rule 4: Same middle bytes 1..4 (ignoring byte 0 upper nibble) and byte 5 within ±32
            val sameBytes1To4 = a[1] == b[1] && a[2] == b[2] && a[3] == b[3] && a[4] == b[4]
            if (sameBytes1To4 && abs(a[5] - b[5]) <= 32) {
                return 40L + abs(a[5] - b[5]).toLong()
            }

            return null
        }

        private fun looseSuffixMacDiff(bssidA: String, bssidB: String): Long {
            val a = parseMacBytes(bssidA) ?: return Long.MAX_VALUE
            val b = parseMacBytes(bssidB) ?: return Long.MAX_VALUE
            if (a[1] == b[1] && a[2] == b[2] && a[3] == b[3] && a[4] == b[4]) {
                return abs(a[5] - b[5]).toLong()
            }
            return abs(macToNormalizedLong(a) - macToNormalizedLong(b))
        }

        private fun macToNormalizedLong(bytes: IntArray): Long {
            val b0 = (bytes[0] and 0xFD).toLong()
            return (b0 shl 40) or
                (bytes[1].toLong() shl 32) or
                (bytes[2].toLong() shl 24) or
                (bytes[3].toLong() shl 16) or
                (bytes[4].toLong() shl 8) or
                bytes[5].toLong()
        }

        private fun bandSortOrderStatic(band: String): Int = when (band) {
            "6 GHz" -> 0
            "5 GHz" -> 1
            "2.4 GHz" -> 2
            else -> 3
        }

        private fun parseMacBytes(mac: String): IntArray? {
            val parts = mac.split(":")
            if (parts.size != 6) return null
            return try {
                IntArray(6) { parts[it].toInt(16) }
            } catch (_: NumberFormatException) {
                null
            }
        }
    }
}

private fun normalizedOuiPrefix(bssid: String): Pair<String, String>? {
    val upper = bssid.uppercase()
    if (upper.length < 8) return null
    val rawPrefix = upper.substring(0, 8)
    val firstByte = rawPrefix.substring(0, 2).toIntOrNull(16) ?: return rawPrefix to rawPrefix
    val cleared = String.format(java.util.Locale.US, "%02X", firstByte and 0xFD) + rawPrefix.substring(2)
    return rawPrefix to cleared
}

private fun detectMeshBrandPrefix(bssid: String): String? {
    val (raw, cleared) = normalizedOuiPrefix(bssid) ?: return null
    fun matches(set: Set<String>) = raw in set || cleared in set
    return when {
        matches(GOOGLE_NEST_OUIS) -> "Wifi Pro"
        matches(EERO_OUIS) -> "eero"
        matches(DECO_TPLINK_OUIS) -> "Deco"
        matches(ORBI_NETGEAR_OUIS) -> "Orbi"
        matches(ASUS_OUIS) -> "AiMesh"
        matches(UNIFI_OUIS) -> "UniFi"
        else -> null
    }
}

private val GOOGLE_NEST_OUIS = setOf(
    "F4:F5:D8", "F4:F5:E8", "54:60:09", "30:FD:38", "48:D6:D5",
    "1C:F2:9A", "20:DF:B9", "70:3A:CB", "94:EB:2C", "A4:77:33",
    "D8:6C:63", "E4:F0:42", "F8:8F:CA", "00:1A:11", "3C:5A:B4",
    "6C:AD:F8", "7C:2E:BD", "B0:00:73", "DC:E5:5B", "44:07:0B",
    "58:CB:52", "84:C0:EF", "C8:D0:83", "D4:F5:47"
)

private val EERO_OUIS = setOf(
    "00:AB:48", "08:9B:F1", "08:F0:1E", "0C:1C:1A", "0C:39:3D",
    "0C:93:A5", "0C:C7:63", "14:22:DB", "18:90:88", "18:A9:ED",
    "20:3A:0C", "44:AC:85", "48:B4:24", "64:97:14", "68:4A:76",
    "88:67:46", "A4:99:A8", "FC:3F:A6"
)

private val DECO_TPLINK_OUIS = setOf(
    "00:0A:EB", "00:14:78", "00:19:E0", "00:1D:0F", "00:21:27",
    "00:23:CD", "00:25:86", "00:31:92", "00:5F:67", "1C:61:B4",
    "34:BC:C3", "50:C7:BF", "60:32:B1", "98:BA:5F", "98:DA:C4",
    "C0:06:C3", "C4:E9:84", "E0:D3:62"
)

private val ORBI_NETGEAR_OUIS = setOf(
    "10:0C:6B", "20:E5:2A", "28:80:88", "2C:30:33", "3C:37:86",
    "44:A5:6E", "6C:B0:CE", "78:D2:94", "8C:3B:AD", "9C:3D:CF",
    "A0:04:60", "A4:2B:8C", "B0:7F:B9", "C0:3F:0E", "E0:46:9A"
)

private val ASUS_OUIS = setOf(
    "04:42:1A", "04:92:26", "04:D4:C4", "08:60:6E", "10:7B:44",
    "18:31:BF", "2C:FD:A1", "38:D5:47", "3C:7C:3F", "40:B0:76",
    "50:46:5D", "60:45:CB", "70:8B:CD", "7C:10:C9", "88:D7:F6",
    "A8:5E:45", "B0:6E:BF", "BC:EE:7B", "D4:5D:64", "F0:2F:74"
)

private val UNIFI_OUIS = setOf(
    "04:18:D6", "18:E8:29", "24:5A:4C", "24:A4:3C", "44:D9:E7",
    "60:22:32", "68:72:51", "70:A7:41", "74:83:C2", "78:8A:20",
    "80:2A:A8", "B4:FB:E4", "D8:B3:70", "E0:63:DA", "F0:9F:C2",
    "FC:EC:DA"
)
