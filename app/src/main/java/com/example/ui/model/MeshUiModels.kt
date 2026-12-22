package com.example.ui.model

import com.example.data.MeshPointEntity
import com.example.data.SpeedTestResultEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

enum class CoverageTier(val label: String) {
    OPTIMAL("Optimal"),
    STRONG("Strong"),
    FAIR("Fair"),
    DEAD_ZONE("Dead Zone"),
    UNTESTED("Untested")
}

data class MeshPointSummary(
    val point: MeshPointEntity,
    val latestResult: SpeedTestResultEntity?,
    val avgDownloadMbps: Double?,
    val avgUploadMbps: Double?,
    val avgPingMs: Double?,
    val avgRssiDbm: Int?,
    val testCount: Int,
    val tier: CoverageTier,
    val isCurrentlyConnectedBssid: Boolean
)

fun classifyCoverageTier(latest: SpeedTestResultEntity?): CoverageTier {
    if (latest == null) return CoverageTier.UNTESTED
    val dl = latest.downloadMbps
    val rssi = latest.rssiDbm
    return when {
        dl >= 150.0 && (rssi == null || rssi >= -62) -> CoverageTier.OPTIMAL
        dl >= 60.0 && (rssi == null || rssi >= -70) -> CoverageTier.STRONG
        dl >= 20.0 && (rssi == null || rssi >= -78) -> CoverageTier.FAIR
        else -> CoverageTier.DEAD_ZONE
    }
}

fun formatMbps(value: Double?): String {
    if (value == null) return "—"
    return when {
        value >= 100.0 -> String.format(Locale.US, "%.0f", value)
        value >= 10.0 -> String.format(Locale.US, "%.1f", value)
        else -> String.format(Locale.US, "%.2f", value)
    }
}

fun formatMs(value: Double?): String {
    if (value == null) return "—"
    return if (value >= 100.0) "${value.roundToInt()}" else String.format(Locale.US, "%.1f", value)
}

fun formatPercent(value: Double?): String {
    if (value == null) return "—"
    return if (value == 0.0) "0%" else String.format(Locale.US, "%.1f%%", value)
}

fun formatRelativeTime(timestampMs: Long): String {
    val diffSec = ((System.currentTimeMillis() - timestampMs) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60 -> "Just now"
        diffSec < 3600 -> "${diffSec / 60}m ago"
        diffSec < 86_400 -> "${diffSec / 3600}h ago"
        diffSec < 172_800 -> "Yesterday"
        else -> SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(timestampMs))
    }
}

fun formatFullTimestamp(timestampMs: Long): String {
    return SimpleDateFormat("MMM d, yyyy · HH:mm:ss", Locale.getDefault()).format(Date(timestampMs))
}

fun buildShareReport(summaries: List<MeshPointSummary>, results: List<SpeedTestResultEntity>): String {
    val sb = StringBuilder()
    sb.appendLine("MeshPulse Wi-Fi Survey Report")
    sb.appendLine("Generated: ${formatFullTimestamp(System.currentTimeMillis())}")
    sb.appendLine()
    val tested = summaries.filter { it.latestResult != null }
        .sortedByDescending { it.latestResult?.downloadMbps ?: 0.0 }
    if (tested.isEmpty()) {
        sb.appendLine("No mesh points tested yet.")
    } else {
        sb.appendLine("RANKED MESH POINTS (${tested.size})")
        sb.appendLine("--------------------------------")
        tested.forEachIndexed { index, summary ->
            val r = summary.latestResult ?: return@forEachIndexed
            val rssiStr = r.rssiDbm?.let { "$it dBm" } ?: "N/A"
            val bandStr = com.example.network.WifiTelemetry.bandLabelForFrequency(r.frequencyMhz)
            sb.appendLine(
                "${index + 1}. ${summary.point.name} (${summary.point.floorLabel}) — ${summary.tier.label}\n" +
                    "   Down: ${formatMbps(r.downloadMbps)} Mbps | Up: ${formatMbps(r.uploadMbps)} Mbps | " +
                    "Ping: ${formatMs(r.pingMs)} ms | Jitter: ${formatMs(r.jitterMs)} ms\n" +
                    "   Signal: $rssiStr | Band: $bandStr | BSSID: ${r.bssid ?: "Hidden"}"
            )
        }
        val fastest = tested.first().latestResult?.downloadMbps ?: 0.0
        val slowest = tested.last().latestResult?.downloadMbps ?: 0.0
        sb.appendLine()
        sb.appendLine("Spread (Fastest vs Weakest): ${formatMbps(fastest - slowest)} Mbps")
    }
    if (results.isNotEmpty()) {
        sb.appendLine("Total recorded tests: ${results.size}")
    }
    return sb.toString()
}
