package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.network.SpeedTestPhase
import com.example.network.SpeedTestProgress
import com.example.network.TestMode
import com.example.network.WifiTelemetry
import com.example.ui.components.SpeedometerGauge
import com.example.ui.components.WifiTelemetryBanner
import com.example.ui.components.iconVector
import com.example.ui.model.MeshPointSummary
import com.example.ui.model.formatMbps
import com.example.ui.model.formatMs
import com.example.ui.model.formatPercent
import com.example.ui.theme.DownloadSky
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.InkOnAccent
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.PulseCyan
import com.example.ui.theme.PulseCyanContainer
import com.example.ui.theme.SignalWeak
import com.example.ui.theme.SignalWeakBg
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceHigh
import com.example.ui.theme.SlateSurfaceHighest
import com.example.ui.theme.UploadAmber

@Composable
fun TestScreen(
    telemetry: WifiTelemetry,
    summaries: List<MeshPointSummary>,
    selectedPointId: Long?,
    testMode: TestMode,
    progress: SpeedTestProgress,
    onSelectPoint: (Long?) -> Unit,
    onAddPointClick: () -> Unit,
    onAutoDetectClick: () -> Unit,
    onStartMeshTestClick: () -> Unit,
    onSelectMode: (TestMode) -> Unit,
    onStartOrStop: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onCopyBssid: (String) -> Unit,
    onAboutClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isRunning = progress.phase == SpeedTestPhase.PING ||
        progress.phase == SpeedTestPhase.DOWNLOAD ||
        progress.phase == SpeedTestPhase.UPLOAD
    val matchedByBssid = summaries.firstOrNull { it.isCurrentlyConnectedBssid }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        color = InkPrimary
                    )
                    Text(
                        text = stringResource(R.string.test_screen_title),
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Live link speed / standard badge on header right
                    if (telemetry.bestLinkSpeedMbps != null) {
                        Column(
                            horizontalAlignment = Alignment.End,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(SlateSurface)
                                .border(1.dp, HairlineBorder, RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "${telemetry.bestLinkSpeedMbps} Mbps",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = PulseCyan
                            )
                            Text(
                                text = telemetry.wifiStandardLabel ?: stringResource(R.string.wifi_link_speed),
                                style = MaterialTheme.typography.labelSmall,
                                color = InkTertiary
                            )
                        }
                    }
                    IconButton(
                        onClick = onAboutClick,
                        modifier = Modifier.testTag("open_about_sheet_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = stringResource(R.string.cd_open_about),
                            tint = InkSecondary
                        )
                    }
                }
            }

            // Live Wi-Fi RF Telemetry Strip
            WifiTelemetryBanner(
                telemetry = telemetry,
                matchedPointName = matchedByBssid?.point?.name,
                onRequestLocationPermission = onRequestLocationPermission,
                onCopyBssid = onCopyBssid
            )

            // Mesh Point Quick Selector Strip
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.test_select_point),
                        style = MaterialTheme.typography.labelLarge,
                        color = InkSecondary
                    )
                    if (matchedByBssid != null && selectedPointId != matchedByBssid.point.id) {
                        Text(
                            text = "Use matched: ${matchedByBssid.point.name}",
                            style = MaterialTheme.typography.labelSmall,
                            color = PulseCyan,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onSelectPoint(matchedByBssid.point.id) }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = selectedPointId == null,
                        onClick = { onSelectPoint(null) },
                        label = { Text("Quick") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PulseCyanContainer,
                            selectedLabelColor = PulseCyan
                        ),
                        modifier = Modifier.testTag("point_chip_quick")
                    )

                    summaries.forEach { summary ->
                        val selected = selectedPointId == summary.point.id
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectPoint(summary.point.id) },
                            leadingIcon = {
                                Icon(
                                    imageVector = summary.point.roomIcon.iconVector(),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = summary.point.name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PulseCyanContainer,
                                selectedLabelColor = PulseCyan,
                                selectedLeadingIconColor = PulseCyan
                            ),
                            modifier = Modifier.testTag("point_chip_${summary.point.id}")
                        )
                    }

                    FilterChip(
                        selected = false,
                        onClick = onAutoDetectClick,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Radar,
                                contentDescription = stringResource(R.string.cd_auto_detect),
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(stringResource(R.string.action_auto_detect)) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = PulseCyanContainer,
                            labelColor = PulseCyan,
                            iconColor = PulseCyan
                        ),
                        modifier = Modifier.testTag("auto_detect_quick_chip")
                    )

                    FilterChip(
                        selected = false,
                        onClick = onAddPointClick,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.cd_add_mesh_point),
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(stringResource(R.string.test_add_point)) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = SlateSurfaceHigh,
                            labelColor = InkPrimary,
                            iconColor = InkSecondary
                        ),
                        modifier = Modifier.testTag("add_point_quick_chip")
                    )
                }
            }

            // Centerpiece Speedometer Gauge
            SpeedometerGauge(
                progress = progress,
                modifier = Modifier.padding(top = 4.dp)
            )

            // Active phase linear bar
            AnimatedVisibility(visible = isRunning) {
                LinearProgressIndicator(
                    progress = { progress.progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = when (progress.phase) {
                        SpeedTestPhase.DOWNLOAD -> DownloadSky
                        SpeedTestPhase.UPLOAD -> UploadAmber
                        else -> PulseCyan
                    },
                    trackColor = SlateSurfaceHighest,
                    strokeCap = StrokeCap.Round
                )
            }

            // Error Banner (honest error state, zero fake fallback)
            AnimatedVisibility(visible = progress.phase == SpeedTestPhase.ERROR && progress.errorMessage != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SignalWeakBg)
                        .border(1.dp, SignalWeak.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = SignalWeak,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = progress.errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = InkPrimary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Primary Start / Stop CTA Button
            Button(
                onClick = onStartOrStop,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isRunning) SignalWeak else PulseCyan,
                    contentColor = if (isRunning) InkPrimary else InkOnAccent
                ),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("start_stop_speed_test_button")
            ) {
                Icon(
                    imageVector = if (isRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when {
                        isRunning -> stringResource(R.string.test_stop)
                        progress.phase == SpeedTestPhase.COMPLETED -> stringResource(R.string.test_retest)
                        progress.phase == SpeedTestPhase.ERROR -> stringResource(R.string.action_retry)
                        else -> stringResource(R.string.test_start)
                    },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }

            // Guided Whole-Home Mesh Test entry banner
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SlateSurface)
                    .border(1.dp, PulseCyan.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                    .clickable(enabled = !isRunning) { onStartMeshTestClick() }
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag("open_mesh_test_button"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(PulseCyanContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Route,
                        contentDescription = null,
                        tint = PulseCyan,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.mesh_test_run_cta),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = InkPrimary
                    )
                    Text(
                        text = stringResource(R.string.mesh_test_run_cta_sub),
                        style = MaterialTheme.typography.labelSmall,
                        color = InkSecondary
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = PulseCyan,
                    modifier = Modifier.size(22.dp)
                )
            }

            // Download & Upload Readout Cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ThroughputCard(
                    label = stringResource(R.string.label_download),
                    value = formatMbps(progress.downloadMbps),
                    accent = DownloadSky,
                    isDown = true,
                    isActive = progress.phase == SpeedTestPhase.DOWNLOAD,
                    modifier = Modifier.weight(1f)
                )
                ThroughputCard(
                    label = stringResource(R.string.label_upload),
                    value = formatMbps(progress.uploadMbps),
                    accent = UploadAmber,
                    isDown = false,
                    isActive = progress.phase == SpeedTestPhase.UPLOAD,
                    modifier = Modifier.weight(1f)
                )
            }

            // Ping / Jitter / Loss Instrument Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(SlateSurface)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(18.dp))
                    .padding(vertical = 14.dp, horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                LatencyStat(stringResource(R.string.label_ping), formatMs(progress.pingMs), "ms")
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(34.dp)
                        .background(HairlineBorder)
                )
                LatencyStat(stringResource(R.string.label_jitter), formatMs(progress.jitterMs), "ms")
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(34.dp)
                        .background(HairlineBorder)
                )
                LatencyStat(stringResource(R.string.label_loss), formatPercent(progress.packetLossPct), "")
            }

            // Test Profile Selector (Quick / Standard / Thorough)
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier.fillMaxWidth()
            ) {
                TestMode.entries.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = testMode == mode,
                        onClick = { onSelectMode(mode) },
                        enabled = !isRunning,
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = TestMode.entries.size
                        ),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = PulseCyanContainer,
                            activeContentColor = PulseCyan,
                            inactiveContainerColor = SlateSurface,
                            inactiveContentColor = InkSecondary,
                            activeBorderColor = PulseCyan.copy(alpha = 0.5f),
                            inactiveBorderColor = HairlineBorder
                        ),
                        modifier = Modifier.testTag("mode_chip_${mode.name.lowercase()}")
                    ) {
                        Text(mode.label, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            // Diagnostic Footer (Local IP / Gateway / Channel)
            if (telemetry.localIp != null || telemetry.gatewayIp != null || telemetry.channelNumber != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "IP ${telemetry.localIp ?: "—"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkTertiary
                    )
                    Text(
                        text = "GW ${telemetry.gatewayIp ?: "—"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkTertiary
                    )
                    Text(
                        text = telemetry.channelNumber?.let { stringResource(R.string.wifi_channel, it) } ?: "—",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkTertiary
                    )
                }
            }
        }
    }
}

@Composable
private fun ThroughputCard(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    isDown: Boolean,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(SlateSurface)
            .border(
                width = if (isActive) 1.5.dp else 1.dp,
                color = if (isActive) accent.copy(alpha = 0.8f) else HairlineBorder,
                shape = RoundedCornerShape(18.dp)
            )
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = if (isDown) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = InkSecondary
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.headlineMedium,
                color = if (value == "—") InkTertiary else InkPrimary
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Mbps",
                style = MaterialTheme.typography.labelSmall,
                color = InkTertiary,
                modifier = Modifier.padding(bottom = 3.dp)
            )
        }
    }
}

@Composable
private fun LatencyStat(label: String, value: String, unit: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = InkTertiary
        )
        Spacer(modifier = Modifier.height(3.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = if (value == "—") InkTertiary else InkPrimary
            )
            if (unit.isNotEmpty()) {
                Spacer(modifier = Modifier.width(2.dp))
                Text(
                    text = unit,
                    style = MaterialTheme.typography.labelSmall,
                    color = InkSecondary,
                    modifier = Modifier.padding(bottom = 1.dp)
                )
            }
        }
    }
}
