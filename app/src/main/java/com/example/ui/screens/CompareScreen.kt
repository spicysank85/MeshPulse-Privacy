package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.SpeedTestResultEntity
import com.example.network.WifiTelemetry
import com.example.ui.components.BandBadge
import com.example.ui.components.CoverageTierBadge
import com.example.ui.components.ThroughputComparisonChart
import com.example.ui.components.accentColor
import com.example.ui.components.iconVector
import com.example.ui.model.MeshPointSummary
import com.example.ui.model.classifyCoverageTier
import com.example.ui.model.formatMbps
import com.example.ui.model.formatMs
import com.example.ui.theme.DownloadSky
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.PulseCyan
import com.example.ui.theme.PulseCyanContainer
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceHigh
import com.example.ui.theme.UploadAmber

private val bandOptions = listOf("All", "6 GHz", "5 GHz", "2.4 GHz")

@Composable
fun CompareScreen(
    summaries: List<MeshPointSummary>,
    allResults: List<SpeedTestResultEntity>,
    selectedBand: String,
    onSelectBand: (String) -> Unit,
    onShareReport: () -> Unit,
    onStartMeshTestClick: () -> Unit,
    onPointClick: (MeshPointSummary) -> Unit,
    modifier: Modifier = Modifier
) {
    // Build per-band summaries from ALL recorded tests (not just each point's latest overall test)
    val bandSummariesByFilter = remember(summaries, allResults) {
        bandOptions.associateWith { band ->
            summaries.map { base ->
                val bandTests = allResults.filter { res ->
                    res.meshPointId == base.point.id &&
                        (band == "All" || WifiTelemetry.bandLabelForFrequency(res.frequencyMhz) == band)
                }
                val latestOnBand = bandTests.maxByOrNull { it.timestampMs }
                val rssiValues = bandTests.mapNotNull { it.rssiDbm }
                base.copy(
                    latestResult = latestOnBand,
                    avgDownloadMbps = bandTests.takeIf { it.isNotEmpty() }?.map { it.downloadMbps }?.average(),
                    avgUploadMbps = bandTests.takeIf { it.isNotEmpty() }?.map { it.uploadMbps }?.average(),
                    avgPingMs = bandTests.takeIf { it.isNotEmpty() }?.map { it.pingMs }?.average(),
                    avgRssiDbm = rssiValues.takeIf { it.isNotEmpty() }?.average()?.toInt(),
                    testCount = bandTests.size,
                    tier = classifyCoverageTier(latestOnBand)
                )
            }
        }
    }

    val bandCounts = remember(bandSummariesByFilter) {
        bandOptions.associateWith { band ->
            bandSummariesByFilter[band].orEmpty().count { it.latestResult != null }
        }
    }

    val filteredRanked = remember(bandSummariesByFilter, selectedBand) {
        bandSummariesByFilter[selectedBand].orEmpty()
            .filter { summary ->
                if (selectedBand == "All") true
                else summary.latestResult != null
            }
            .sortedWith(
                compareByDescending<MeshPointSummary> { it.latestResult != null }
                    .thenByDescending { it.latestResult?.downloadMbps ?: -1.0 }
            )
    }

    val testedCount = filteredRanked.count { it.latestResult != null }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.compare_screen_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = InkPrimary
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onStartMeshTestClick,
                        modifier = Modifier.testTag("compare_mesh_test_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Route,
                            contentDescription = stringResource(R.string.mesh_test_title),
                            tint = PulseCyan
                        )
                    }
                    IconButton(
                        onClick = onShareReport,
                        enabled = summaries.any { it.latestResult != null },
                        modifier = Modifier.testTag("share_report_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = stringResource(R.string.cd_share_report),
                            tint = if (summaries.any { it.latestResult != null }) PulseCyan else InkTertiary
                        )
                    }
                }
            }

            // Band filter chips with exact tested point counts per band
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                bandOptions.forEach { band ->
                    val count = bandCounts[band] ?: 0
                    FilterChip(
                        selected = selectedBand == band,
                        onClick = { onSelectBand(band) },
                        label = { Text("$band ($count)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PulseCyanContainer,
                            selectedLabelColor = PulseCyan
                        ),
                        modifier = Modifier.testTag("band_filter_${band.lowercase().replace(" ", "_")}")
                    )
                }
            }

            if (testedCount == 0) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(24.dp))
                        .background(SlateSurface)
                        .border(1.dp, HairlineBorder, RoundedCornerShape(24.dp))
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .background(PulseCyanContainer, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BarChart,
                            contentDescription = null,
                            tint = PulseCyan,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.compare_empty_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = InkPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (selectedBand == "All") {
                            stringResource(R.string.compare_empty_body)
                        } else {
                            stringResource(R.string.compare_band_empty_hint, selectedBand)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    item {
                        ThroughputComparisonChart(summaries = filteredRanked)
                    }

                    item {
                        Text(
                            text = stringResource(R.string.compare_ranking),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = InkSecondary,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }

                    itemsIndexed(filteredRanked, key = { _, s -> s.point.id }) { index, summary ->
                        val baseSummary = summaries.firstOrNull { it.point.id == summary.point.id } ?: summary
                        RankedMeshPointCard(
                            rank = index + 1,
                            summary = summary,
                            allBandsForPoint = summary.point.knownBandList,
                            onClick = { onPointClick(baseSummary) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RankedMeshPointCard(
    rank: Int,
    summary: MeshPointSummary,
    allBandsForPoint: List<String>,
    onClick: () -> Unit
) {
    val accent = summary.tier.accentColor()
    val result = summary.latestResult

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(SlateSurface)
            .border(1.dp, HairlineBorder, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(14.dp)
            .testTag("ranked_point_card_${summary.point.id}"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .background(SlateSurfaceHigh, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "#$rank",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (result != null) PulseCyan else InkTertiary
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Icon(
                imageVector = summary.point.roomIcon.iconVector(),
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = summary.point.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${summary.point.floorLabel} · ${summary.testCount} ${if (summary.testCount == 1) "test" else "tests"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                    if (allBandsForPoint.size > 1) {
                        Text(
                            text = allBandsForPoint.joinToString("/").replace(" GHz", ""),
                            style = MaterialTheme.typography.labelSmall,
                            color = InkTertiary
                        )
                    }
                }
            }
            CoverageTierBadge(tier = summary.tier)
        }

        if (result != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CompactMetric("Down", "${formatMbps(result.downloadMbps)}", "Mbps", DownloadSky)
                CompactMetric("Up", "${formatMbps(result.uploadMbps)}", "Mbps", UploadAmber)
                CompactMetric("Ping", "${formatMs(result.pingMs)}", "ms", PulseCyan)
                CompactMetric("Signal", result.rssiDbm?.toString() ?: "—", "dBm", accent)
                BandBadge(bandLabel = WifiTelemetry.bandLabelForFrequency(result.frequencyMhz))
            }
        }
    }
}

@Composable
private fun CompactMetric(
    label: String,
    value: String,
    unit: String,
    color: androidx.compose.ui.graphics.Color
) {
    Column {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = InkTertiary)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = color
            )
            Spacer(modifier = Modifier.width(2.dp))
            Text(text = unit, style = MaterialTheme.typography.labelSmall, color = InkTertiary)
        }
    }
}
