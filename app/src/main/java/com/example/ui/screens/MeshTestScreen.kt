package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.WifiFind
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.MeshPointEntity
import com.example.network.DistanceSource
import com.example.network.LinkStrengthLabel
import com.example.network.MeshDistanceEstimator
import com.example.network.MeshPointDistanceLink
import com.example.network.SpeedTestPhase
import com.example.network.SpeedTestProgress
import com.example.network.TestMode
import com.example.network.WifiTelemetry
import com.example.ui.components.BandBadge
import com.example.ui.components.SpeedometerGauge
import com.example.ui.components.iconVector
import com.example.ui.model.MeshHealthGrade
import com.example.ui.model.MeshHealthSummary
import com.example.ui.model.MeshTestItemStatus
import com.example.ui.model.MeshTestPointItem
import com.example.ui.model.MeshTestSessionState
import com.example.ui.model.MeshTestStage
import com.example.ui.model.computeMeshHealthSummary
import com.example.ui.model.formatMbps
import com.example.ui.model.formatMs
import com.example.ui.theme.DownloadSky
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.InkOnAccent
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PulseCyan
import com.example.ui.theme.PulseCyanContainer
import com.example.ui.theme.SignalFair
import com.example.ui.theme.SignalGood
import com.example.ui.theme.SignalOptimal
import com.example.ui.theme.SignalWeak
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceHigh
import com.example.ui.theme.SlateSurfaceHighest
import com.example.ui.theme.UploadAmber

@Composable
fun MeshTestScreen(
    session: MeshTestSessionState,
    allMeshPoints: List<MeshPointEntity>,
    telemetry: WifiTelemetry,
    progress: SpeedTestProgress,
    onClose: () -> Unit,
    onOpenAutoDetect: () -> Unit,
    onTogglePointSelection: (Long) -> Unit,
    onSelectMode: (TestMode) -> Unit,
    onToggleAutoStartOnRoam: () -> Unit,
    onStartSession: () -> Unit,
    onRunCurrentPoint: () -> Unit,
    onNextPoint: () -> Unit,
    onSkipPoint: () -> Unit,
    onJumpToPoint: (Int) -> Unit,
    onFinishEarly: () -> Unit,
    onShareReport: (MeshHealthSummary, List<MeshTestPointItem>) -> Unit,
    onDoneToCompare: () -> Unit
) {
    BackHandler { onClose() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            when (session.stage) {
                MeshTestStage.SETUP -> MeshTestSetupView(
                    session = session,
                    allMeshPoints = allMeshPoints,
                    telemetry = telemetry,
                    onClose = onClose,
                    onOpenAutoDetect = onOpenAutoDetect,
                    onTogglePoint = onTogglePointSelection,
                    onSelectMode = onSelectMode,
                    onToggleAutoRoam = onToggleAutoStartOnRoam,
                    onStart = onStartSession
                )
                MeshTestStage.WALKING -> MeshTestWalkingView(
                    session = session,
                    telemetry = telemetry,
                    progress = progress,
                    onClose = onClose,
                    onFinishEarly = onFinishEarly,
                    onToggleAutoRoam = onToggleAutoStartOnRoam,
                    onRunCurrent = onRunCurrentPoint,
                    onNextPoint = onNextPoint,
                    onSkip = onSkipPoint,
                    onJumpTo = onJumpToPoint
                )
                MeshTestStage.SUMMARY -> MeshTestSummaryView(
                    session = session,
                    onClose = onClose,
                    onShare = onShareReport,
                    onDoneCompare = onDoneToCompare
                )
            }
        }
    }
}

@Composable
private fun MeshTestSetupView(
    session: MeshTestSessionState,
    allMeshPoints: List<MeshPointEntity>,
    telemetry: WifiTelemetry,
    onClose: () -> Unit,
    onOpenAutoDetect: () -> Unit,
    onTogglePoint: (Long) -> Unit,
    onSelectMode: (TestMode) -> Unit,
    onToggleAutoRoam: () -> Unit,
    onStart: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Route,
                contentDescription = null,
                tint = PulseCyan,
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.mesh_test_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = InkPrimary
                )
                Text(
                    text = stringResource(R.string.mesh_test_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("close_mesh_test_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_close_mesh_test),
                    tint = InkSecondary
                )
            }
        }

        if (allMeshPoints.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(SlateSurface)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(22.dp))
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Radar,
                    contentDescription = null,
                    tint = PulseCyan,
                    modifier = Modifier.size(44.dp)
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.mesh_test_no_points),
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary
                )
                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = onOpenAutoDetect,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PulseCyan,
                        contentColor = InkOnAccent
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_auto_detect))
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(allMeshPoints, key = { it.id }) { point ->
                    val checked = point.id in session.selectedPointIds
                    val isConnected = telemetry.displayBssid != null && point.matchesBssid(telemetry.displayBssid)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(SlateSurface)
                            .border(
                                width = 1.dp,
                                color = if (isConnected) PulseCyan.copy(alpha = 0.55f) else HairlineBorder,
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable { onTogglePoint(point.id) }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { onTogglePoint(point.id) },
                            colors = CheckboxDefaults.colors(
                                checkedColor = PulseCyan,
                                checkmarkColor = InkOnAccent
                            )
                        )
                        Icon(
                            imageVector = point.roomIcon.iconVector(),
                            contentDescription = null,
                            tint = if (isConnected) PulseCyan else InkSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = point.name,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isConnected) {
                                    Text(
                                        text = "Connected",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PulseCyan,
                                        modifier = Modifier
                                            .background(PulseCyanContainer, RoundedCornerShape(999.dp))
                                            .padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            Text(
                                text = buildString {
                                    append(point.floorLabel)
                                    if (point.knownBandList.isNotEmpty()) {
                                        append(" · ")
                                        append(point.knownBandList.joinToString("/").replace(" GHz", ""))
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = InkTertiary
                            )
                        }
                    }
                }
            }

            // Test mode selector
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                TestMode.entries.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = session.mode == mode,
                        onClick = { onSelectMode(mode) },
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
                        )
                    ) {
                        Text(mode.label, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            // Auto-start when phone roams onto target node
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SlateSurface)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                    .clickable { onToggleAutoRoam() }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.mesh_test_auto_roam),
                        style = MaterialTheme.typography.titleSmall,
                        color = InkPrimary
                    )
                    Text(
                        text = stringResource(R.string.mesh_test_auto_roam_desc),
                        style = MaterialTheme.typography.labelSmall,
                        color = InkSecondary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = session.autoStartOnRoam,
                    onCheckedChange = { onToggleAutoRoam() },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = InkOnAccent,
                        checkedTrackColor = PulseCyan
                    )
                )
            }

            Button(
                onClick = onStart,
                enabled = session.selectedPointIds.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PulseCyan,
                    contentColor = InkOnAccent
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("start_mesh_walk_test_button")
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.mesh_test_start_btn, session.selectedPointIds.size),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}

@Composable
private fun MeshTestWalkingView(
    session: MeshTestSessionState,
    telemetry: WifiTelemetry,
    progress: SpeedTestProgress,
    onClose: () -> Unit,
    onFinishEarly: () -> Unit,
    onToggleAutoRoam: () -> Unit,
    onRunCurrent: () -> Unit,
    onNextPoint: () -> Unit,
    onSkip: () -> Unit,
    onJumpTo: (Int) -> Unit
) {
    val item = session.currentItem ?: return
    val isRunning = item.status == MeshTestItemStatus.TESTING ||
        progress.phase == SpeedTestPhase.PING ||
        progress.phase == SpeedTestPhase.DOWNLOAD ||
        progress.phase == SpeedTestPhase.UPLOAD
    val isDone = item.status == MeshTestItemStatus.COMPLETED && item.result != null
    val hasRemainingPending = session.items.indices.any {
        it != session.currentIndex && session.items[it].status == MeshTestItemStatus.PENDING
    }
    val matchedCurrentNode = telemetry.displayBssid != null && item.point.matchesBssid(telemetry.displayBssid)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_close_mesh_test),
                    tint = InkSecondary
                )
            }
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Point ${session.currentIndex + 1} of ${session.items.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = PulseCyan
                )
                Text(
                    text = item.point.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TextButton(
                onClick = onFinishEarly,
                enabled = session.completedCount >= 1
            ) {
                Text(
                    text = stringResource(R.string.mesh_test_finish_early),
                    color = if (session.completedCount >= 1) PulseCyan else InkTertiary
                )
            }
        }

        // Segmented Walk-Test Progress Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            session.items.forEachIndexed { idx, step ->
                val color = when {
                    step.status == MeshTestItemStatus.COMPLETED -> SignalOptimal
                    idx == session.currentIndex -> PulseCyan
                    step.status == MeshTestItemStatus.SKIPPED -> SignalFair
                    step.status == MeshTestItemStatus.ERROR -> SignalWeak
                    else -> SlateSurfaceHighest
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(color)
                        .clickable { onJumpTo(idx) }
                )
            }
        }

        // Live Node Roaming Watch Card (with live approx. distance when target beacon is visible)
        val liveTargetDistance = remember(session.liveReadings, item.point.id) {
            session.liveDistanceToCurrentTarget()
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(if (matchedCurrentNode) SignalOptimal.copy(alpha = 0.12f) else SlateSurface)
                .border(
                    width = 1.dp,
                    color = if (matchedCurrentNode) SignalOptimal.copy(alpha = 0.5f) else HairlineBorder,
                    shape = RoundedCornerShape(16.dp)
                )
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (matchedCurrentNode) Icons.Rounded.CheckCircle else Icons.Rounded.WifiFind,
                    contentDescription = null,
                    tint = if (matchedCurrentNode) SignalOptimal else SignalFair,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            session.autoStartCountdownSec != null ->
                                "Node matched — starting in ${session.autoStartCountdownSec}s…"
                            matchedCurrentNode ->
                                "Locked onto ${item.point.name}"
                            telemetry.displayBssid != null ->
                                "Walk closer to ${item.point.name}"
                            else ->
                                "Ready to test ${item.point.name}"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (matchedCurrentNode) SignalOptimal else InkPrimary
                    )
                    Text(
                        text = buildString {
                            if (telemetry.displayBssid != null) append(telemetry.displayBssid)
                            if (telemetry.bandLabel != "—") append(" · ${telemetry.bandLabel}")
                            if (telemetry.rssiDbm != null) append(" · ${telemetry.rssiDbm} dBm")
                        }.ifBlank { "Wi-Fi telemetry active" },
                        style = MaterialTheme.typography.labelSmall,
                        color = InkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BandBadge(bandLabel = telemetry.bandLabel)
            }
            if (liveTargetDistance != null && !matchedCurrentNode) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(SlateSurfaceHigh)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Straighten,
                        contentDescription = null,
                        tint = PulseCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(
                            R.string.mesh_test_est_away,
                            MeshDistanceEstimator.formatApproxDistance(liveTargetDistance.approxMeters),
                            liveTargetDistance.rssiDbm
                        ),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = InkPrimary
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = liveTargetDistance.bandLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = InkTertiary
                    )
                }
            }
        }

        // Queue Pills (tap any node to jump directly to it)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            session.items.forEachIndexed { idx, step ->
                val isActive = idx == session.currentIndex
                val bg = when {
                    isActive -> PulseCyanContainer
                    step.status == MeshTestItemStatus.COMPLETED -> SignalOptimal.copy(alpha = 0.14f)
                    else -> SlateSurface
                }
                val borderCol = when {
                    isActive -> PulseCyan
                    step.status == MeshTestItemStatus.COMPLETED -> SignalOptimal.copy(alpha = 0.45f)
                    else -> HairlineBorder
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(bg)
                        .border(1.dp, borderCol, RoundedCornerShape(999.dp))
                        .clickable { onJumpTo(idx) }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (step.status == MeshTestItemStatus.COMPLETED) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = SignalOptimal, modifier = Modifier.size(14.dp))
                    }
                    Text(
                        text = step.point.name,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (isActive) PulseCyan else InkPrimary,
                        maxLines = 1
                    )
                    if (step.result != null) {
                        Text(
                            text = formatMbps(step.result.downloadMbps),
                            style = MaterialTheme.typography.labelSmall,
                            color = SignalOptimal
                        )
                    }
                }
            }
        }

        // Speedometer Gauge
        SpeedometerGauge(progress = progress)

        // Error card if this point failed
        AnimatedVisibility(visible = item.status == MeshTestItemStatus.ERROR && item.errorMessage != null) {
            Text(
                text = item.errorMessage.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = SignalWeak,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SignalWeak.copy(alpha = 0.12f))
                    .padding(12.dp)
            )
        }

        // Live / Final Metrics Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SlateSurface)
                .border(1.dp, HairlineBorder, RoundedCornerShape(16.dp))
                .padding(vertical = 12.dp, horizontal = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            WalkMetric("Down", formatMbps(item.result?.downloadMbps ?: progress.downloadMbps), "Mbps", DownloadSky)
            WalkMetric("Up", formatMbps(item.result?.uploadMbps ?: progress.uploadMbps), "Mbps", UploadAmber)
            WalkMetric("Ping", formatMs(item.result?.pingMs ?: progress.pingMs), "ms", PulseCyan)
            WalkMetric("Signal", (item.result?.rssiDbm ?: telemetry.rssiDbm)?.toString() ?: "—", "dBm", InkPrimary)
        }

        // Primary Actions
        Button(
            onClick = {
                when {
                    isRunning -> onRunCurrent()
                    isDone -> onNextPoint()
                    else -> onRunCurrent()
                }
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isRunning) SignalWeak else PulseCyan,
                contentColor = if (isRunning) InkPrimary else InkOnAccent
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("mesh_walk_primary_action_button")
        ) {
            Icon(
                imageVector = when {
                    isRunning -> Icons.Rounded.Stop
                    isDone -> Icons.Rounded.SkipNext
                    else -> Icons.Rounded.PlayArrow
                },
                contentDescription = null,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = when {
                    isRunning -> stringResource(R.string.test_stop)
                    isDone && hasRemainingPending -> stringResource(R.string.mesh_test_next_point)
                    isDone -> stringResource(R.string.mesh_test_view_summary)
                    else -> stringResource(R.string.mesh_test_this_point)
                },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isDone) {
                TextButton(onClick = onRunCurrent) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = InkSecondary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.test_retest), color = InkPrimary)
                }
            } else {
                TextButton(onClick = onToggleAutoRoam) {
                    Text(
                        text = if (session.autoStartOnRoam) "Auto-start: ON" else "Auto-start: OFF",
                        color = if (session.autoStartOnRoam) PulseCyan else InkTertiary
                    )
                }
            }

            if (!isDone) {
                TextButton(onClick = onSkip) {
                    Text(stringResource(R.string.mesh_test_skip), color = InkSecondary)
                }
            }
        }
    }
}

@Composable
private fun MeshTestSummaryView(
    session: MeshTestSessionState,
    onClose: () -> Unit,
    onShare: (MeshHealthSummary, List<MeshTestPointItem>) -> Unit,
    onDoneCompare: () -> Unit
) {
    val summary = remember(session.items, session.neighborReadingsByPointId) {
        computeMeshHealthSummary(session.items, session.neighborReadingsByPointId)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.mesh_test_health_score),
                style = MaterialTheme.typography.headlineMedium,
                color = InkPrimary
            )
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close_mesh_test), tint = InkSecondary)
            }
        }

        if (summary == null) {
            Text(
                text = "No points were completed during this mesh test.",
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary
            )
            Button(
                onClick = onClose,
                colors = ButtonDefaults.buttonColors(containerColor = PulseCyan, contentColor = InkOnAccent)
            ) {
                Text("Close")
            }
            return
        }

        val gradeColor = when (summary.grade) {
            MeshHealthGrade.EXCELLENT -> SignalOptimal
            MeshHealthGrade.STRONG -> SignalGood
            MeshHealthGrade.UNEVEN -> SignalFair
            MeshHealthGrade.NEEDS_TUNING -> SignalWeak
        }

        // Hero Mesh Health Score Ring
        Box(
            modifier = Modifier.size(172.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 14.dp.toPx()
                val arcSize = Size(size.width - stroke, size.height - stroke)
                val topLeft = Offset(stroke / 2f, stroke / 2f)
                drawArc(
                    color = SlateSurfaceHighest,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke)
                )
                drawArc(
                    color = gradeColor,
                    startAngle = -90f,
                    sweepAngle = (summary.score / 100f) * 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "${summary.score}",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 44.sp,
                    color = InkPrimary
                )
                Text(
                    text = summary.grade.label.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 1.2.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = gradeColor
                )
            }
        }

        // 4 KPI Grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SummaryKpiTile(stringResource(R.string.mesh_test_avg_down), "${formatMbps(summary.avgDownloadMbps)} Mbps", DownloadSky, Modifier.weight(1f))
            SummaryKpiTile(stringResource(R.string.mesh_test_consistency), "${summary.consistencyPct}%", gradeColor, Modifier.weight(1f))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SummaryKpiTile(stringResource(R.string.mesh_test_max_ping), "${formatMs(summary.maxPingMs)} ms", PulseCyan, Modifier.weight(1f))
            SummaryKpiTile(stringResource(R.string.mesh_test_unique_nodes), "${summary.distinctBssidCount}/${summary.testedCount}", UploadAmber, Modifier.weight(1f))
        }

        // Real Actionable Placement & Roaming Insight
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(gradeColor.copy(alpha = 0.10f))
                .border(1.dp, gradeColor.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Rounded.Lightbulb,
                contentDescription = null,
                tint = gradeColor,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = stringResource(R.string.mesh_test_insight),
                    style = MaterialTheme.typography.labelLarge,
                    color = gradeColor
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = summary.recommendation,
                    style = MaterialTheme.typography.bodySmall,
                    color = InkPrimary
                )
            }
        }

        // Approx. Distances Between Points (based on RF signal strength)
        if (summary.distanceLinks.isNotEmpty()) {
            MeshDistanceLinksCard(links = summary.distanceLinks)
        }

        // Ranked Points from this Walk Test
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            session.completedItems
                .sortedByDescending { it.result!!.downloadMbps }
                .forEachIndexed { idx, item ->
                    val r = item.result!!
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(SlateSurface)
                            .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "#${idx + 1}",
                            style = MaterialTheme.typography.labelMedium,
                            color = PulseCyan,
                            modifier = Modifier.width(28.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.point.name,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = InkPrimary
                            )
                            Text(
                                text = "${r.rssiDbm?.let { "$it dBm" } ?: "—"} · ${WifiTelemetry.bandLabelForFrequency(r.frequencyMhz)} · ${r.bssid ?: "Hidden"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.ArrowDownward, contentDescription = null, tint = DownloadSky, modifier = Modifier.size(13.dp))
                                Text(
                                    text = formatMbps(r.downloadMbps),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = InkPrimary
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.ArrowUpward, contentDescription = null, tint = UploadAmber, modifier = Modifier.size(13.dp))
                                Text(
                                    text = formatMbps(r.uploadMbps),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkSecondary
                                )
                            }
                        }
                    }
                }
        }

        // Footer buttons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = { onShare(summary, session.items) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, tint = PulseCyan, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Share", color = PulseCyan)
            }
            Button(
                onClick = onDoneCompare,
                colors = ButtonDefaults.buttonColors(
                    containerColor = PulseCyan,
                    contentColor = InkOnAccent
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1.4f)
                    .height(50.dp)
                    .testTag("mesh_test_done_button")
            ) {
                Text(stringResource(R.string.mesh_test_done_compare), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun WalkMetric(label: String, value: String, unit: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = InkTertiary)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = if (value == "—") InkTertiary else color
            )
            Spacer(modifier = Modifier.width(2.dp))
            Text(text = unit, style = MaterialTheme.typography.labelSmall, color = InkTertiary)
        }
    }
}

@Composable
private fun SummaryKpiTile(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(SlateSurface)
            .border(1.dp, HairlineBorder, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = InkSecondary)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold
            ),
            color = accent
        )
    }
}

@Composable
private fun MeshDistanceLinksCard(links: List<MeshPointDistanceLink>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SlateSurface)
            .border(1.dp, HairlineBorder, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Straighten,
                contentDescription = null,
                tint = PulseCyan,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = stringResource(R.string.mesh_test_distances_title),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = InkPrimary
            )
        }

        links.forEach { link ->
            val linkColor = when (link.strengthLabel) {
                LinkStrengthLabel.EXCELLENT -> SignalOptimal
                LinkStrengthLabel.GOOD -> SignalGood
                LinkStrengthLabel.FAIR -> SignalFair
                LinkStrengthLabel.WEAK -> SignalWeak
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SlateSurfaceHigh)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${link.fromPointName} ↔ ${link.toPointName}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = MeshDistanceEstimator.formatApproxDistance(link.approxMeters),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = linkColor
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${link.rssiDbm} dBm · ${link.bandLabel} · ${link.strengthLabel.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkSecondary
                    )
                    Text(
                        text = link.source.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (link.source == DistanceSource.DIRECT_SCAN) PulseCyan else InkTertiary,
                        modifier = Modifier
                            .background(
                                color = if (link.source == DistanceSource.DIRECT_SCAN) PulseCyanContainer else SlateSurfaceHighest,
                                shape = RoundedCornerShape(999.dp)
                            )
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
        }

        Text(
            text = stringResource(R.string.mesh_test_distances_disclaimer),
            style = MaterialTheme.typography.labelSmall,
            color = InkTertiary
        )
    }
}
