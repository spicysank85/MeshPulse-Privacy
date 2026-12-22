package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CallMerge
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MeshNodeRole
import com.example.data.MeshPointEntity
import com.example.data.RoomIconKey
import com.example.data.SpeedTestResultEntity
import com.example.network.WifiTelemetry
import com.example.ui.model.MeshPointSummary
import com.example.ui.model.formatFullTimestamp
import com.example.ui.model.formatMbps
import com.example.ui.model.formatMs
import com.example.ui.model.formatPercent
import com.example.ui.theme.DownloadSky
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.InkOnAccent
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.PulseCyan
import com.example.ui.theme.PulseCyanContainer
import com.example.ui.theme.SignalWeak
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceHigh
import com.example.ui.theme.UploadAmber

private val quickRoomTemplates = listOf(
    "Living Room" to RoomIconKey.LIVING,
    "Office" to RoomIconKey.OFFICE,
    "Bedroom" to RoomIconKey.BEDROOM,
    "Kitchen" to RoomIconKey.KITCHEN,
    "Hallway" to RoomIconKey.HALLWAY,
    "Basement" to RoomIconKey.BASEMENT,
    "Patio" to RoomIconKey.PATIO
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditMeshPointSheet(
    existing: MeshPointEntity?,
    currentBssid: String?,
    onDismiss: () -> Unit,
    onSave: (name: String, floor: String, role: MeshNodeRole, icon: RoomIconKey, bindBssid: Boolean) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
    var floor by remember(existing) { mutableStateOf(existing?.floorLabel ?: "Main Floor") }
    var role by remember(existing) { mutableStateOf(existing?.nodeRole ?: MeshNodeRole.NODE) }
    var icon by remember(existing) { mutableStateOf(existing?.roomIcon ?: RoomIconKey.ROUTER) }
    var bindBssid by remember(existing) { mutableStateOf(existing?.bssidHint != null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SlateSurface,
        contentColor = InkPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(
                    if (existing == null) R.string.sheet_add_point_title else R.string.sheet_edit_point_title
                ),
                style = MaterialTheme.typography.titleLarge,
                color = InkPrimary
            )

            // Quick room templates (only for new points)
            if (existing == null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickRoomTemplates.forEach { (label, roomIcon) ->
                        FilterChip(
                            selected = name == label,
                            onClick = {
                                name = label
                                icon = roomIcon
                            },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PulseCyanContainer,
                                selectedLabelColor = PulseCyan
                            ),
                            modifier = Modifier.testTag("template_chip_${label.lowercase().replace(" ", "_")}")
                        )
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.field_point_name)) },
                placeholder = { Text(stringResource(R.string.field_point_name_hint)) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PulseCyan,
                    unfocusedBorderColor = HairlineBorder,
                    focusedLabelColor = PulseCyan,
                    unfocusedLabelColor = InkSecondary,
                    cursorColor = PulseCyan
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("point_name_input")
            )

            OutlinedTextField(
                value = floor,
                onValueChange = { floor = it },
                label = { Text(stringResource(R.string.field_floor_label)) },
                placeholder = { Text(stringResource(R.string.field_floor_hint)) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PulseCyan,
                    unfocusedBorderColor = HairlineBorder,
                    focusedLabelColor = PulseCyan,
                    unfocusedLabelColor = InkSecondary,
                    cursorColor = PulseCyan
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("point_floor_input")
            )

            // Role selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.field_role),
                    style = MaterialTheme.typography.labelLarge,
                    color = InkSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MeshNodeRole.entries.forEach { option ->
                        val selected = role == option
                        FilterChip(
                            selected = selected,
                            onClick = { role = option },
                            label = {
                                Text(
                                    text = option.label.replace(" Router", "").replace(" Node", "").replace(" Spot", ""),
                                    maxLines = 1
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PulseCyanContainer,
                                selectedLabelColor = PulseCyan
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Room Icon selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.field_icon),
                    style = MaterialTheme.typography.labelLarge,
                    color = InkSecondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RoomIconKey.entries.forEach { key ->
                        val selected = icon == key
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) PulseCyanContainer else SlateSurfaceHigh)
                                .border(
                                    width = 1.dp,
                                    color = if (selected) PulseCyan else HairlineBorder,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { icon = key },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = key.iconVector(),
                                contentDescription = key.label,
                                tint = if (selected) PulseCyan else InkSecondary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            // Bind current connected BSSID option
            if (currentBssid != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SlateSurfaceHigh)
                        .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.field_bssid_bind),
                            style = MaterialTheme.typography.titleSmall,
                            color = InkPrimary
                        )
                        Text(
                            text = stringResource(R.string.field_bssid_bind_desc, currentBssid),
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = bindBssid,
                        onCheckedChange = { bindBssid = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = InkOnAccent,
                            checkedTrackColor = PulseCyan
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(stringResource(R.string.action_cancel), color = InkSecondary)
                }
                Button(
                    onClick = { onSave(name, floor, role, icon, bindBssid) },
                    enabled = name.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PulseCyan,
                        contentColor = InkOnAccent
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1.3f)
                        .testTag("save_mesh_point_button")
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PointDetailSheet(
    summary: MeshPointSummary,
    pointResults: List<SpeedTestResultEntity>,
    otherPoints: List<MeshPointEntity>,
    onDismiss: () -> Unit,
    onTestHere: () -> Unit,
    onEdit: () -> Unit,
    onMergeInto: (MeshPointEntity) -> Unit,
    onDelete: () -> Unit,
    onCopyBssid: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showMergeDialog by remember { mutableStateOf(false) }

    if (showMergeDialog) {
        AlertDialog(
            onDismissRequest = { showMergeDialog = false },
            containerColor = SlateSurface,
            titleContentColor = InkPrimary,
            textContentColor = InkSecondary,
            title = {
                Text(stringResource(R.string.merge_dialog_title, summary.point.name))
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    otherPoints.forEach { target ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(SlateSurfaceHigh)
                                .border(1.dp, HairlineBorder, RoundedCornerShape(12.dp))
                                .clickable {
                                    showMergeDialog = false
                                    onMergeInto(target)
                                }
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = target.roomIcon.iconVector(),
                                contentDescription = null,
                                tint = PulseCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(target.name, style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                                if (target.knownBandList.isNotEmpty()) {
                                    Text(
                                        target.knownBandList.joinToString(" · "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = InkSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMergeDialog = false }) {
                    Text(stringResource(R.string.action_cancel), color = InkSecondary)
                }
            }
        )
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SlateSurface,
        contentColor = InkPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .background(summary.tier.accentColor().copy(alpha = 0.16f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = summary.point.roomIcon.iconVector(),
                        contentDescription = summary.point.roomIcon.label,
                        tint = summary.tier.accentColor(),
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = summary.point.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = InkPrimary
                    )
                    Text(
                        text = "${summary.point.floorLabel} · ${summary.point.nodeRole.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                }
                CoverageTierBadge(tier = summary.tier)
            }

            if (summary.latestResult != null) {
                val r = summary.latestResult
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MiniMetricTile(
                        label = "Download",
                        value = formatMbps(r.downloadMbps),
                        unit = "Mbps",
                        accent = DownloadSky,
                        modifier = Modifier.weight(1f)
                    )
                    MiniMetricTile(
                        label = "Upload",
                        value = formatMbps(r.uploadMbps),
                        unit = "Mbps",
                        accent = UploadAmber,
                        modifier = Modifier.weight(1f)
                    )
                    MiniMetricTile(
                        label = "Ping",
                        value = formatMs(r.pingMs),
                        unit = "ms",
                        accent = PulseCyan,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Trend sparkline if multiple tests recorded
                if (pointResults.size >= 2) {
                    val chronological = pointResults.sortedBy { it.timestampMs }
                        .map { it.downloadMbps.toFloat() }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(SlateSurfaceHigh)
                            .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Download trend (${pointResults.size} runs)",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkSecondary
                        )
                        LiveWaveformSparkline(
                            samples = chronological,
                            accentColor = DownloadSky,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                        )
                    }
                }

                // Technical metadata lines
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SlateSurfaceHigh)
                        .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DiagRow("Signal", r.rssiDbm?.let { "$it dBm" } ?: "—")
                    DiagRow("Band", WifiTelemetry.bandLabelForFrequency(r.frequencyMhz))
                    DiagRow("Link Speed", r.linkSpeedMbps?.let { "$it Mbps" } ?: "—")
                    DiagRow("Last Tested", formatFullTimestamp(r.timestampMs))
                    if (summary.point.knownBandList.isNotEmpty()) {
                        DiagRow(
                            "Detected Bands",
                            summary.point.knownBandList.joinToString(" · ")
                        )
                    }
                    if (summary.point.knownBssids.size > 1) {
                        DiagRow(
                            "Linked Radios",
                            summary.point.knownBssids.joinToString("\n")
                        )
                    }
                    if (!r.bssid.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onCopyBssid(r.bssid) }
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("BSSID", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(r.bssid, style = MaterialTheme.typography.labelSmall, color = InkPrimary)
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = stringResource(R.string.action_copy_bssid),
                                    tint = PulseCyan,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                Text(
                    text = "No tests recorded at this mesh point yet. Walk to ${summary.point.name} and run a real speed test.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary
                )
            }

            Button(
                onClick = onTestHere,
                colors = ButtonDefaults.buttonColors(
                    containerColor = PulseCyan,
                    contentColor = InkOnAccent
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("sheet_test_here_button")
            ) {
                Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.action_test_here))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = onEdit, modifier = Modifier.testTag("sheet_edit_point_button")) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, tint = InkSecondary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.action_edit), color = InkPrimary)
                }
                if (otherPoints.isNotEmpty()) {
                    TextButton(
                        onClick = { showMergeDialog = true },
                        modifier = Modifier.testTag("sheet_merge_point_button")
                    ) {
                        Icon(Icons.Rounded.CallMerge, contentDescription = null, tint = PulseCyan, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.action_merge_into), color = PulseCyan)
                    }
                }
                TextButton(onClick = onDelete, modifier = Modifier.testTag("sheet_delete_point_button")) {
                    Icon(Icons.Rounded.Delete, contentDescription = null, tint = SignalWeak, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.action_delete), color = SignalWeak)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultDetailSheet(
    result: SpeedTestResultEntity,
    onDismiss: () -> Unit,
    onCopyBssid: (String) -> Unit,
    onDelete: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SlateSurface,
        contentColor = InkPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = result.meshPointNameSnapshot ?: "Quick Test",
                        style = MaterialTheme.typography.titleLarge,
                        color = InkPrimary
                    )
                    Text(
                        text = formatFullTimestamp(result.timestampMs),
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                }
                BandBadge(bandLabel = WifiTelemetry.bandLabelForFrequency(result.frequencyMhz))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MiniMetricTile("Download", formatMbps(result.downloadMbps), "Mbps", DownloadSky, Modifier.weight(1f))
                MiniMetricTile("Upload", formatMbps(result.uploadMbps), "Mbps", UploadAmber, Modifier.weight(1f))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MiniMetricTile("Ping", formatMs(result.pingMs), "ms", PulseCyan, Modifier.weight(1f))
                MiniMetricTile("Jitter", formatMs(result.jitterMs), "ms", InkPrimary, Modifier.weight(1f))
                MiniMetricTile("Loss", formatPercent(result.packetLossPct), "", InkSecondary, Modifier.weight(1f))
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SlateSurfaceHigh)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DiagRow("Network", result.networkType)
                DiagRow("SSID", result.ssid ?: "Protected / Hidden")
                DiagRow("Signal Strength", result.rssiDbm?.let { "$it dBm" } ?: "—")
                val channel = WifiTelemetry.channelForFrequency(result.frequencyMhz)
                DiagRow(
                    "Frequency",
                    result.frequencyMhz?.let { "$it MHz${channel?.let { ch -> " (Ch $ch)" } ?: ""}" } ?: "—"
                )
                DiagRow("Standard", result.wifiStandard ?: "—")
                DiagRow("Link Speed", result.linkSpeedMbps?.let { "$it Mbps" } ?: "—")
                DiagRow("Local IP", result.localIp ?: "—")
                DiagRow("Gateway IP", result.gatewayIp ?: "—")
                DiagRow("Profile", result.testMode)
                if (!result.bssid.isNullOrBlank()) {
                    HorizontalDivider(color = HairlineBorder)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onCopyBssid(result.bssid) }
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Node BSSID", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(result.bssid, style = MaterialTheme.typography.labelSmall, color = PulseCyan)
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = stringResource(R.string.action_copy_bssid),
                                tint = PulseCyan,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onDelete,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("result_delete_button")
            ) {
                Icon(Icons.Rounded.Delete, contentDescription = null, tint = SignalWeak, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.action_delete), color = SignalWeak)
            }
        }
    }
}

@Composable
private fun MiniMetricTile(
    label: String,
    value: String,
    unit: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(SlateSurfaceHigh)
            .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = InkSecondary
        )
        Spacer(modifier = Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = com.example.ui.theme.JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = accent
            )
            if (unit.isNotEmpty()) {
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = unit,
                    style = MaterialTheme.typography.labelSmall,
                    color = InkTertiary,
                    modifier = Modifier.padding(bottom = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun DiagRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
        Text(value, style = MaterialTheme.typography.labelSmall, color = InkPrimary)
    }
}
