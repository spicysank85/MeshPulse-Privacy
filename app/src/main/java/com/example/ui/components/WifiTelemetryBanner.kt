package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.network.ActiveNetworkType
import com.example.network.WifiTelemetry
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.InkOnAccent
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.PulseCyan
import com.example.ui.theme.SignalFair
import com.example.ui.theme.SignalWeak
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceHigh

@Composable
fun WifiTelemetryBanner(
    telemetry: WifiTelemetry,
    matchedPointName: String?,
    onRequestLocationPermission: () -> Unit,
    onCopyBssid: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val signalColor = telemetry.signalQuality.accentColor()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Primary RF Telemetry Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(SlateSurface)
                .border(1.dp, HairlineBorder, RoundedCornerShape(18.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(
                        color = when (telemetry.networkType) {
                            ActiveNetworkType.WIFI -> signalColor.copy(alpha = 0.14f)
                            ActiveNetworkType.OFFLINE -> SignalWeak.copy(alpha = 0.14f)
                            else -> SignalFair.copy(alpha = 0.14f)
                        },
                        shape = RoundedCornerShape(12.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                when (telemetry.networkType) {
                    ActiveNetworkType.WIFI -> SignalBarsMeter(
                        bars = telemetry.signalBars,
                        activeColor = signalColor,
                        size = 20.dp,
                        contentDescriptionText = stringResource(
                            R.string.cd_signal_meter,
                            telemetry.signalQuality.label
                        )
                    )
                    ActiveNetworkType.OFFLINE -> Icon(
                        imageVector = Icons.Rounded.WifiOff,
                        contentDescription = stringResource(R.string.wifi_offline),
                        tint = SignalWeak,
                        modifier = Modifier.size(20.dp)
                    )
                    ActiveNetworkType.CELLULAR -> Icon(
                        imageVector = Icons.Rounded.CellTower,
                        contentDescription = stringResource(R.string.wifi_cellular),
                        tint = SignalFair,
                        modifier = Modifier.size(20.dp)
                    )
                    else -> Icon(
                        imageVector = Icons.Rounded.Wifi,
                        contentDescription = telemetry.networkType.label,
                        tint = PulseCyan,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = when {
                            telemetry.networkType == ActiveNetworkType.OFFLINE -> stringResource(R.string.wifi_offline)
                            telemetry.networkType == ActiveNetworkType.CELLULAR -> stringResource(R.string.wifi_cellular)
                            telemetry.displaySsid != null -> telemetry.displaySsid!!
                            else -> stringResource(R.string.wifi_unknown_ssid)
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    BandBadge(bandLabel = telemetry.bandLabel)
                }

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (telemetry.displayBssid != null) {
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onCopyBssid(telemetry.displayBssid!!) }
                                .padding(end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = telemetry.displayBssid!!,
                                style = MaterialTheme.typography.labelSmall,
                                color = InkSecondary,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = stringResource(R.string.action_copy_bssid),
                                tint = InkTertiary,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    } else if (telemetry.networkType == ActiveNetworkType.WIFI) {
                        Text(
                            text = telemetry.wifiStandardLabel ?: "Wi-Fi Connected",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkSecondary
                        )
                    } else if (telemetry.gatewayIp != null) {
                        Text(
                            text = "GW ${telemetry.gatewayIp}",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkSecondary
                        )
                    }

                    if (matchedPointName != null) {
                        Text(
                            text = "· $matchedPointName",
                            style = MaterialTheme.typography.labelSmall,
                            color = PulseCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (telemetry.rssiDbm != null) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${telemetry.rssiDbm}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = signalColor
                    )
                    Text(
                        text = "dBm",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkTertiary
                    )
                    if (telemetry.rssiHistory.size >= 3) {
                        Spacer(modifier = Modifier.height(2.dp))
                        RssiMiniSparkline(
                            rssiSamples = telemetry.rssiHistory,
                            color = signalColor,
                            modifier = Modifier
                                .width(42.dp)
                                .height(12.dp)
                        )
                    }
                }
            }
        }

        // BSSID Roaming Notification Pill
        AnimatedVisibility(visible = telemetry.lastBssidRoamedFrom != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(PulseCyan.copy(alpha = 0.12f))
                    .border(1.dp, PulseCyan.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.SwapHoriz,
                    contentDescription = null,
                    tint = PulseCyan,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${stringResource(R.string.wifi_roamed_notice)}: ${telemetry.displayBssid ?: "New AP"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = PulseCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Non-blocking inline permission prompt when Android masks SSID/BSSID
        AnimatedVisibility(
            visible = telemetry.networkType == ActiveNetworkType.WIFI && !telemetry.hasLocationPermission
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SlateSurfaceHigh)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocationOn,
                    contentDescription = null,
                    tint = PulseCyan,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.wifi_permission_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = InkPrimary
                    )
                    Text(
                        text = stringResource(R.string.wifi_permission_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = onRequestLocationPermission,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PulseCyan,
                        contentColor = InkOnAccent
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("enable_location_permission_button")
                ) {
                    Text(
                        text = stringResource(R.string.wifi_permission_grant),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun RssiMiniSparkline(
    rssiSamples: List<Int>,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (rssiSamples.size < 2) return@Canvas
        val minDbm = -95f
        val maxDbm = -30f
        val stepX = size.width / (rssiSamples.size - 1)
        val path = Path()
        rssiSamples.forEachIndexed { idx, dbm ->
            val norm = ((dbm - minDbm) / (maxDbm - minDbm)).coerceIn(0f, 1f)
            val x = idx * stepX
            val y = size.height - norm * size.height
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}
