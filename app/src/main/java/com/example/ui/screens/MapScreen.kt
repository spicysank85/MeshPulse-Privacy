package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MeshNodeRole
import com.example.network.LinkStrengthLabel
import com.example.network.MeshDistanceEstimator
import com.example.network.MeshPointDistanceLink
import com.example.ui.components.accentColor
import com.example.ui.components.iconVector
import com.example.ui.model.MeshPointSummary
import com.example.ui.model.formatMbps
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.InkOnAccent
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.PulseCyan
import com.example.ui.theme.SignalOptimal
import com.example.ui.theme.SignalWeak
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceHigh
import kotlin.math.roundToInt

@Composable
fun MapScreen(
    summaries: List<MeshPointSummary>,
    distanceLinks: Map<Long, MeshPointDistanceLink>,
    onAddPointClick: () -> Unit,
    onAutoDetectClick: () -> Unit,
    onStartMeshTestClick: () -> Unit,
    onNodeTap: (MeshPointSummary) -> Unit,
    onNodeMoved: (id: Long, x: Float, y: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val tested = summaries.filter { it.latestResult != null }
    val fastest = tested.maxByOrNull { it.latestResult?.downloadMbps ?: 0.0 }
    val weakest = tested.minByOrNull { it.latestResult?.downloadMbps ?: 0.0 }
    val spreadMbps = if (fastest != null && weakest != null && tested.size >= 2) {
        (fastest.latestResult!!.downloadMbps - weakest.latestResult!!.downloadMbps).coerceAtLeast(0.0)
    } else null

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.map_screen_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = InkPrimary
                    )
                    Text(
                        text = stringResource(R.string.map_hint_drag),
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                if (summaries.isNotEmpty()) {
                    IconButton(
                        onClick = onStartMeshTestClick,
                        modifier = Modifier.testTag("map_mesh_test_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Route,
                            contentDescription = stringResource(R.string.mesh_test_title),
                            tint = PulseCyan
                        )
                    }
                }
                IconButton(
                    onClick = onAutoDetectClick,
                    modifier = Modifier.testTag("map_auto_detect_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Radar,
                        contentDescription = stringResource(R.string.cd_auto_detect),
                        tint = PulseCyan
                    )
                }
                Button(
                    onClick = onAddPointClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PulseCyan,
                        contentColor = InkOnAccent
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("map_add_point_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.test_add_point))
                }
            }

            // Summary KPI Strip
            if (summaries.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MapStatPill(
                        label = stringResource(R.string.map_fastest),
                        value = fastest?.let { "${formatMbps(it.latestResult?.downloadMbps)}" } ?: "—",
                        sub = fastest?.point?.name ?: "Untested",
                        accent = SignalOptimal,
                        modifier = Modifier.weight(1f)
                    )
                    MapStatPill(
                        label = stringResource(R.string.map_weakest),
                        value = weakest?.let { "${formatMbps(it.latestResult?.downloadMbps)}" } ?: "—",
                        sub = weakest?.point?.name ?: "Untested",
                        accent = if (weakest != null && tested.size >= 2) SignalWeak else InkSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    MapStatPill(
                        label = stringResource(R.string.map_spread),
                        value = spreadMbps?.let { formatMbps(it) } ?: "—",
                        sub = "Mbps gap",
                        accent = PulseCyan,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Empty state with generated isometric floorplan illustration
            if (summaries.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(24.dp))
                        .background(SlateSurface)
                        .border(1.dp, HairlineBorder, RoundedCornerShape(24.dp))
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_mesh_empty_state_1797856543010),
                        contentDescription = stringResource(R.string.cd_mesh_illustration),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(185.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .border(1.dp, HairlineBorder, RoundedCornerShape(18.dp))
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Text(
                        text = stringResource(R.string.map_empty_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = InkPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.map_empty_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onAutoDetectClick,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PulseCyan,
                                contentColor = InkOnAccent
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("map_empty_auto_detect_button")
                        ) {
                            Icon(Icons.Rounded.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_auto_detect))
                        }
                        OutlinedButton(
                            onClick = onAddPointClick,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("map_empty_add_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = InkPrimary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.test_add_point), color = InkPrimary)
                        }
                    }
                }
            } else {
                // Interactive Drag-to-Position Mesh Coverage Canvas
                val livePositions = remember { mutableStateMapOf<Long, Offset>() }
                LaunchedEffect(summaries) {
                    summaries.forEach { s ->
                        if (s.point.id !in livePositions) {
                            livePositions[s.point.id] = Offset(s.point.positionX, s.point.positionY)
                        }
                    }
                    // Clean removed nodes
                    val validIds = summaries.map { it.point.id }.toSet()
                    livePositions.keys.toList().filter { it !in validIds }.forEach { livePositions.remove(it) }
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(24.dp))
                        .background(SlateSurface)
                        .border(1.dp, HairlineBorder, RoundedCornerShape(24.dp))
                ) {
                    val density = LocalDensity.current
                    val canvasW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                    val canvasH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                    val nodeHalfPx = with(density) { 42.dp.toPx() }

                    // Architectural blueprint grid + mesh topology links + coverage rings
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val gridStep = 36.dp.toPx()
                        val gridColor = Color(0xFF192431)
                        var x = 0f
                        while (x <= size.width) {
                            drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                            x += gridStep
                        }
                        var y = 0f
                        while (y <= size.height) {
                            drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                            y += gridStep
                        }

                        // Find hub node (Primary Router, else first node)
                        val hub = summaries.firstOrNull { it.point.nodeRole == MeshNodeRole.PRIMARY }
                            ?: summaries.firstOrNull()

                        // Draw concentric coverage signal rings around each node
                        summaries.forEach { s ->
                            val pos = livePositions[s.point.id] ?: Offset(s.point.positionX, s.point.positionY)
                            val cx = pos.x * size.width
                            val cy = pos.y * size.height
                            val tierColor = s.tier.accentColor()
                            val ringRadius = when (s.point.nodeRole) {
                                MeshNodeRole.PRIMARY -> size.minDimension * 0.24f
                                MeshNodeRole.NODE -> size.minDimension * 0.20f
                                MeshNodeRole.SPOT -> size.minDimension * 0.14f
                            }
                            drawCircle(
                                color = tierColor.copy(alpha = if (s.isCurrentlyConnectedBssid) 0.14f else 0.08f),
                                radius = ringRadius,
                                center = Offset(cx, cy)
                            )
                            drawCircle(
                                color = tierColor.copy(alpha = if (s.isCurrentlyConnectedBssid) 0.42f else 0.20f),
                                radius = ringRadius * 0.65f,
                                center = Offset(cx, cy),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx())
                            )
                        }

                        // Draw dashed mesh backhaul lines connecting nodes to the hub
                        if (hub != null) {
                            val hubNorm = livePositions[hub.point.id] ?: Offset(hub.point.positionX, hub.point.positionY)
                            val hubPt = Offset(hubNorm.x * size.width, hubNorm.y * size.height)
                            val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                            summaries.forEach { s ->
                                if (s.point.id != hub.point.id) {
                                    val posNorm = livePositions[s.point.id] ?: Offset(s.point.positionX, s.point.positionY)
                                    val targetPt = Offset(posNorm.x * size.width, posNorm.y * size.height)
                                    drawLine(
                                        color = s.tier.accentColor().copy(alpha = 0.42f),
                                        start = hubPt,
                                        end = targetPt,
                                        strokeWidth = 2.dp.toPx(),
                                        pathEffect = dash
                                    )
                                }
                            }
                        }
                    }

                    // Midpoint approx. distance labels along each hub-to-node backhaul link
                    val hubSummary = summaries.firstOrNull { it.point.nodeRole == MeshNodeRole.PRIMARY }
                        ?: summaries.firstOrNull()
                    if (hubSummary != null && distanceLinks.isNotEmpty()) {
                        val hubNorm = livePositions[hubSummary.point.id]
                            ?: Offset(hubSummary.point.positionX, hubSummary.point.positionY)
                        summaries.forEach { s ->
                            val link = distanceLinks[s.point.id]
                            if (s.point.id != hubSummary.point.id && link != null) {
                                val posNorm = livePositions[s.point.id] ?: Offset(s.point.positionX, s.point.positionY)
                                val midX = ((hubNorm.x + posNorm.x) * 0.5f * canvasW - with(density) { 36.dp.toPx() }).roundToInt()
                                val midY = ((hubNorm.y + posNorm.y) * 0.5f * canvasH - with(density) { 11.dp.toPx() }).roundToInt()
                                val badgeColor = when (link.strengthLabel) {
                                    LinkStrengthLabel.EXCELLENT -> SignalOptimal
                                    LinkStrengthLabel.GOOD -> PulseCyan
                                    LinkStrengthLabel.FAIR -> Color(0xFFF5A623)
                                    LinkStrengthLabel.WEAK -> SignalWeak
                                }
                                Text(
                                    text = "${MeshDistanceEstimator.formatApproxDistanceShort(link.approxMeters)} · ${link.rssiDbm}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = badgeColor,
                                    maxLines = 1,
                                    modifier = Modifier
                                        .offset { IntOffset(midX, midY) }
                                        .background(SlateSurface.copy(alpha = 0.94f), RoundedCornerShape(999.dp))
                                        .border(1.dp, badgeColor.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    // Draggable Interactive Mesh Point Pins
                    summaries.forEach { summary ->
                        val normPos = livePositions[summary.point.id]
                            ?: Offset(summary.point.positionX, summary.point.positionY)
                        val tierColor = summary.tier.accentColor()
                        val offsetX = (normPos.x * canvasW - nodeHalfPx).roundToInt()
                        val offsetY = (normPos.y * canvasH - nodeHalfPx).roundToInt()

                        Column(
                            modifier = Modifier
                                .offset { IntOffset(offsetX, offsetY) }
                                .width(84.dp)
                                .pointerInput(summary.point.id) {
                                    detectDragGestures(
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            val current = livePositions[summary.point.id]
                                                ?: Offset(summary.point.positionX, summary.point.positionY)
                                            val nextX = (current.x + dragAmount.x / canvasW).coerceIn(0.10f, 0.90f)
                                            val nextY = (current.y + dragAmount.y / canvasH).coerceIn(0.12f, 0.88f)
                                            livePositions[summary.point.id] = Offset(nextX, nextY)
                                        },
                                        onDragEnd = {
                                            val finalPos = livePositions[summary.point.id] ?: return@detectDragGestures
                                            onNodeMoved(summary.point.id, finalPos.x, finalPos.y)
                                        }
                                    )
                                }
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onNodeTap(summary) }
                                .padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(SlateSurfaceHigh)
                                    .border(
                                        width = if (summary.isCurrentlyConnectedBssid) 2.5.dp else 1.5.dp,
                                        color = if (summary.isCurrentlyConnectedBssid) PulseCyan else tierColor,
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = summary.point.roomIcon.iconVector(),
                                    contentDescription = summary.point.name,
                                    tint = if (summary.isCurrentlyConnectedBssid) PulseCyan else tierColor,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = summary.point.name,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = InkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .background(SlateSurface.copy(alpha = 0.88f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                            Text(
                                text = summary.latestResult?.let { "${formatMbps(it.downloadMbps)} Mbps" } ?: "Tap to test",
                                style = MaterialTheme.typography.labelSmall,
                                color = tierColor,
                                maxLines = 1,
                                modifier = Modifier
                                    .background(SlateSurface.copy(alpha = 0.82f), RoundedCornerShape(5.dp))
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MapStatPill(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(SlateSurface)
            .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 9.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = InkTertiary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold
            ),
            color = accent,
            maxLines = 1
        )
        Text(
            text = sub,
            style = MaterialTheme.typography.labelSmall,
            color = InkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
