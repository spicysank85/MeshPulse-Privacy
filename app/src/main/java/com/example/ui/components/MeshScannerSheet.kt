package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.network.DetectedMeshNode
import com.example.network.RadioClusterMode
import com.example.network.WifiTelemetry
import com.example.ui.ScannerUiState
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.InkOnAccent
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.PulseCyan
import com.example.ui.theme.PulseCyanContainer
import com.example.ui.theme.SignalFair
import com.example.ui.theme.SignalOptimal
import com.example.ui.theme.SignalWeak
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceHigh

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeshScannerSheet(
    state: ScannerUiState,
    existingPointCount: Int,
    onDismiss: () -> Unit,
    onRescan: () -> Unit,
    onSelectSsid: (String) -> Unit,
    onSelectClusterMode: (RadioClusterMode) -> Unit,
    onRequestPermission: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onImportSelected: (selected: List<DetectedMeshNode>, customNames: Map<String, String>, replaceExisting: Boolean) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val selectedKeys = remember { mutableStateMapOf<String, Boolean>() }
    val customNames = remember { mutableStateMapOf<String, String>() }
    var editingKey by remember { mutableStateOf<String?>(null) }
    var replaceSaved by remember { mutableStateOf(false) }

    // Pre-select newly discovered nodes (or all nodes when replacing saved list)
    LaunchedEffect(state.detectedNodes, replaceSaved) {
        val validKeys = state.detectedNodes.map { it.clusterKey }.toSet()
        selectedKeys.keys.toList().filter { it !in validKeys }.forEach { selectedKeys.remove(it) }
        state.detectedNodes.forEach { node ->
            if (replaceSaved) {
                selectedKeys[node.clusterKey] = true
            } else if (node.clusterKey !in selectedKeys) {
                selectedKeys[node.clusterKey] = node.matchedExistingPointId == null
            }
            if (node.clusterKey !in customNames) {
                customNames[node.clusterKey] = node.suggestedName
            }
        }
    }

    val chosenNodes = state.detectedNodes.filter { selectedKeys[it.clusterKey] == true }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SlateSurface,
        contentColor = InkPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(PulseCyanContainer),
                    contentAlignment = Alignment.Center
                ) {
                    if (state.isScanning) {
                        RadarSweepGlyph(modifier = Modifier.size(30.dp))
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Radar,
                            contentDescription = null,
                            tint = PulseCyan,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.scanner_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = InkPrimary
                    )
                    Text(
                        text = if (state.isScanning) {
                            stringResource(R.string.scanner_scanning)
                        } else if (state.detectedNodes.isNotEmpty() && state.targetSsid != null) {
                            "${state.detectedNodes.size} ${if (state.detectedNodes.size == 1) "point" else "points"} · ${state.rawRadios.size} radios on ${state.targetSsid}"
                        } else {
                            stringResource(R.string.scanner_subtitle)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onRescan,
                    enabled = !state.isScanning,
                    modifier = Modifier.testTag("scanner_rescan_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.action_rescan),
                        tint = if (state.isScanning) InkTertiary else PulseCyan
                    )
                }
            }

            // SSID Filter Strip when multiple Wi-Fi networks are visible
            if (state.availableSsids.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    state.availableSsids.take(8).forEach { ssid ->
                        val active = ssid == state.targetSsid
                        FilterChip(
                            selected = active,
                            onClick = { onSelectSsid(ssid) },
                            label = { Text(ssid, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PulseCyanContainer,
                                selectedLabelColor = PulseCyan
                            )
                        )
                    }
                }
            }

            // Grouping mode selector (Smart / MAC / Raw) + exact per-band radio breakdown
            if (state.rawRadios.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SlateSurfaceHigh)
                        .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.scanner_cluster_mode),
                            style = MaterialTheme.typography.titleSmall,
                            color = InkPrimary
                        )
                        if (state.bandBreakdown.isNotEmpty()) {
                            Text(
                                text = state.bandBreakdown,
                                style = MaterialTheme.typography.labelSmall,
                                color = PulseCyan
                            )
                        }
                    }

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        RadioClusterMode.entries.forEachIndexed { idx, mode ->
                            SegmentedButton(
                                selected = state.clusterMode == mode,
                                onClick = { onSelectClusterMode(mode) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = idx,
                                    count = RadioClusterMode.entries.size
                                ),
                                colors = SegmentedButtonDefaults.colors(
                                    activeContainerColor = PulseCyanContainer,
                                    activeContentColor = PulseCyan,
                                    inactiveContainerColor = SlateSurface,
                                    inactiveContentColor = InkSecondary,
                                    activeBorderColor = PulseCyan.copy(alpha = 0.5f),
                                    inactiveBorderColor = HairlineBorder
                                ),
                                modifier = Modifier.testTag("scanner_mode_${mode.name.lowercase()}")
                            ) {
                                Text(mode.label, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }

                    Text(
                        text = stringResource(
                            when (state.clusterMode) {
                                RadioClusterMode.SMART -> R.string.scanner_smart_hint
                                RadioClusterMode.MAC_ONLY -> R.string.scanner_mac_hint
                                RadioClusterMode.RAW -> R.string.scanner_raw_hint
                            }
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = InkSecondary
                    )
                }

                // Convenient Replace Saved toggle when user already has saved entries (e.g., 11 band-split points)
                if (existingPointCount > 0) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(SlateSurfaceHigh)
                            .border(
                                1.dp,
                                if (replaceSaved) PulseCyan.copy(alpha = 0.5f) else HairlineBorder,
                                RoundedCornerShape(12.dp)
                            )
                            .clickable { replaceSaved = !replaceSaved }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.scanner_replace_saved, existingPointCount),
                                style = MaterialTheme.typography.titleSmall,
                                color = InkPrimary
                            )
                            Text(
                                text = stringResource(R.string.scanner_replace_saved_desc),
                                style = MaterialTheme.typography.labelSmall,
                                color = InkSecondary
                            )
                        }
                        Switch(
                            checked = replaceSaved,
                            onCheckedChange = { replaceSaved = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = InkOnAccent,
                                checkedTrackColor = PulseCyan
                            ),
                            modifier = Modifier.testTag("scanner_replace_toggle")
                        )
                    }
                }
            }

            // Permission Missing State
            if (state.permissionMissing) {
                ScannerNoticeCard(
                    icon = Icons.Rounded.LocationOff,
                    accent = SignalFair,
                    message = stringResource(R.string.scanner_permission_needed),
                    actionLabel = stringResource(R.string.wifi_permission_grant),
                    onAction = onRequestPermission
                )
            } else if (state.locationServicesOff) {
                ScannerNoticeCard(
                    icon = Icons.Rounded.LocationOff,
                    accent = SignalFair,
                    message = stringResource(R.string.scanner_location_off),
                    actionLabel = stringResource(R.string.scanner_open_location),
                    onAction = onOpenLocationSettings
                )
            } else if (state.errorMessage != null) {
                ScannerNoticeCard(
                    icon = Icons.Rounded.Radar,
                    accent = SignalWeak,
                    message = state.errorMessage,
                    actionLabel = stringResource(R.string.action_rescan),
                    onAction = onRescan
                )
            } else if (state.isScanning && state.detectedNodes.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    RadarSweepGlyph(modifier = Modifier.size(92.dp))
                    Text(
                        text = stringResource(R.string.scanner_scanning),
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary
                    )
                }
            } else if (state.detectedNodes.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(SlateSurfaceHigh)
                        .border(1.dp, HairlineBorder, RoundedCornerShape(16.dp))
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Router,
                        contentDescription = null,
                        tint = InkTertiary,
                        modifier = Modifier.size(32.dp)
                    )
                    Text(
                        text = stringResource(R.string.scanner_no_results),
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary
                    )
                    OutlinedButton(onClick = onRescan, shape = RoundedCornerShape(12.dp)) {
                        Text(stringResource(R.string.action_rescan), color = PulseCyan)
                    }
                }
            } else {
                AnimatedVisibility(visible = state.wasThrottled && !state.isFreshScan) {
                    Text(
                        text = stringResource(R.string.scanner_throttled_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = InkTertiary
                    )
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.detectedNodes, key = { it.clusterKey }) { node ->
                        DetectedNodeRow(
                            node = node,
                            checked = selectedKeys[node.clusterKey] == true,
                            displayName = customNames[node.clusterKey] ?: node.suggestedName,
                            isEditingName = editingKey == node.clusterKey,
                            onCheckedChange = { isChecked -> selectedKeys[node.clusterKey] = isChecked },
                            onToggleEditName = {
                                editingKey = if (editingKey == node.clusterKey) null else node.clusterKey
                            },
                            onNameChange = { customNames[node.clusterKey] = it }
                        )
                    }
                }
            }

            // Primary Import CTA
            if (!state.permissionMissing && !state.locationServicesOff && state.detectedNodes.isNotEmpty()) {
                Button(
                    onClick = { onImportSelected(chosenNodes, customNames.toMap(), replaceSaved) },
                    enabled = chosenNodes.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PulseCyan,
                        contentColor = InkOnAccent
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("scanner_import_button")
                ) {
                    Text(
                        text = when {
                            chosenNodes.isEmpty() -> stringResource(R.string.scanner_import_none)
                            replaceSaved -> "Replace with ${chosenNodes.size} Points"
                            else -> stringResource(R.string.scanner_import_selected, chosenNodes.size)
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}

@Composable
private fun DetectedNodeRow(
    node: DetectedMeshNode,
    checked: Boolean,
    displayName: String,
    isEditingName: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onToggleEditName: () -> Unit,
    onNameChange: (String) -> Unit
) {
    val quality = WifiTelemetry.signalQualityForRssi(node.strongestRssiDbm)
    val accent = quality.accentColor()
    val bars = when {
        node.strongestRssiDbm >= -55 -> 4
        node.strongestRssiDbm >= -67 -> 3
        node.strongestRssiDbm >= -77 -> 2
        node.strongestRssiDbm >= -87 -> 1
        else -> 0
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SlateSurfaceHigh)
            .border(
                width = 1.dp,
                color = if (node.isConnectedNode) PulseCyan.copy(alpha = 0.55f) else HairlineBorder,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = CheckboxDefaults.colors(
                    checkedColor = PulseCyan,
                    checkmarkColor = InkOnAccent
                )
            )

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (node.isConnectedNode) {
                        StatusTinyPill(stringResource(R.string.scanner_connected_badge), PulseCyan)
                    } else if (node.matchedExistingPointId != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = SignalOptimal,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = stringResource(R.string.scanner_already_saved),
                                style = MaterialTheme.typography.labelSmall,
                                color = SignalOptimal
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(3.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    node.bandLabels.forEach { band ->
                        BandBadge(bandLabel = band)
                    }
                    node.wifiStandardLabel?.let { std ->
                        Text(
                            text = std,
                            style = MaterialTheme.typography.labelSmall,
                            color = InkSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (node.radios.size > 1) {
                        "${node.primaryBssid} (+${node.radios.size - 1} ${if (node.radios.size == 2) "radio" else "radios"})"
                    } else {
                        node.primaryBssid
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = InkTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            Column(horizontalAlignment = Alignment.End) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SignalBarsMeter(bars = bars, activeColor = accent, size = 16.dp)
                    Text(
                        text = "${node.strongestRssiDbm}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = accent
                    )
                }
                Text(
                    text = "dBm",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkTertiary
                )
            }

            IconButton(onClick = onToggleEditName) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = stringResource(R.string.cd_edit_point),
                    tint = if (isEditingName) PulseCyan else InkTertiary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        AnimatedVisibility(visible = isEditingName) {
            OutlinedTextField(
                value = displayName,
                onValueChange = onNameChange,
                label = { Text(stringResource(R.string.field_point_name)) },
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
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun StatusTinyPill(label: String, color: Color) {
    Box(
        modifier = Modifier
            .background(color.copy(alpha = 0.14f), RoundedCornerShape(999.dp))
            .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(999.dp))
            .padding(horizontal = 6.dp, vertical = 1.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color
        )
    }
}

@Composable
private fun ScannerNoticeCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    message: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(accent.copy(alpha = 0.10f))
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = InkPrimary,
                modifier = Modifier.weight(1f)
            )
        }
        Button(
            onClick = onAction,
            colors = ButtonDefaults.buttonColors(
                containerColor = accent,
                contentColor = InkOnAccent
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.align(Alignment.End)
        ) {
            Text(actionLabel)
        }
    }
}

@Composable
private fun RadarSweepGlyph(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "radar_sweep")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "radar_angle"
    )
    Canvas(modifier = modifier) {
        val radius = size.minDimension / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        drawCircle(color = PulseCyan.copy(alpha = 0.25f), radius = radius * 0.92f, center = center, style = Stroke(width = 1.5.dp.toPx()))
        drawCircle(color = PulseCyan.copy(alpha = 0.2f), radius = radius * 0.56f, center = center, style = Stroke(width = 1.2.dp.toPx()))
        drawArc(
            brush = Brush.sweepGradient(
                colors = listOf(Color.Transparent, PulseCyan.copy(alpha = 0.55f), PulseCyan),
                center = center
            ),
            startAngle = angle,
            sweepAngle = 75f,
            useCenter = true,
            topLeft = Offset(center.x - radius * 0.92f, center.y - radius * 0.92f),
            size = Size(radius * 1.84f, radius * 1.84f)
        )
        drawCircle(color = PulseCyan, radius = 3.dp.toPx(), center = center)
    }
}
