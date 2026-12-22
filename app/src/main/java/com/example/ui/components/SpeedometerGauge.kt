package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.network.SpeedTestPhase
import com.example.network.SpeedTestProgress
import com.example.ui.model.formatMbps
import com.example.ui.theme.DownloadSky
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.PulseCyan
import com.example.ui.theme.SignalWeak
import com.example.ui.theme.SlateSurfaceHighest
import com.example.ui.theme.UploadAmber
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sin

/**
 * Nonlinear mapping so both 5–25 Mbps dead zones and 500–1000 Mbps Wi-Fi 6E links read clearly.
 */
private fun speedToGaugeFraction(mbps: Double): Float {
    if (mbps <= 0.0) return 0f
    val maxMbps = 1200.0
    val normalized = ln(1.0 + mbps / 8.0) / ln(1.0 + maxMbps / 8.0)
    return normalized.toFloat().coerceIn(0f, 1f)
}

@Composable
fun SpeedometerGauge(
    progress: SpeedTestProgress,
    modifier: Modifier = Modifier
) {
    val activeMbps = when (progress.phase) {
        SpeedTestPhase.DOWNLOAD, SpeedTestPhase.UPLOAD -> progress.currentMbps
        SpeedTestPhase.COMPLETED -> progress.downloadMbps ?: 0.0
        else -> 0.0
    }

    val targetFraction = when (progress.phase) {
        SpeedTestPhase.PING -> (progress.progress / 0.18f).coerceIn(0f, 1f) * 0.25f
        SpeedTestPhase.DOWNLOAD, SpeedTestPhase.UPLOAD -> speedToGaugeFraction(activeMbps)
        SpeedTestPhase.COMPLETED -> speedToGaugeFraction(progress.downloadMbps ?: 0.0)
        else -> 0f
    }

    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessLow),
        label = "gauge_fraction"
    )

    val accentColor by animateColorAsState(
        targetValue = when (progress.phase) {
            SpeedTestPhase.PING -> PulseCyan
            SpeedTestPhase.DOWNLOAD -> DownloadSky
            SpeedTestPhase.UPLOAD -> UploadAmber
            SpeedTestPhase.COMPLETED -> PulseCyan
            SpeedTestPhase.ERROR -> SignalWeak
            else -> PulseCyan
        },
        label = "gauge_accent"
    )

    val phaseText = when (progress.phase) {
        SpeedTestPhase.IDLE -> "READY"
        SpeedTestPhase.PING -> "MEASURING LATENCY"
        SpeedTestPhase.DOWNLOAD -> "DOWNLOAD"
        SpeedTestPhase.UPLOAD -> "UPLOAD"
        SpeedTestPhase.COMPLETED -> "LAST DOWNLOAD"
        SpeedTestPhase.ERROR -> "TEST FAILED"
        SpeedTestPhase.CANCELLED -> "CANCELLED"
    }

    val displayValue = when (progress.phase) {
        SpeedTestPhase.PING -> progress.pingMs?.let { String.format(java.util.Locale.US, "%.0f", it) } ?: "…"
        SpeedTestPhase.IDLE, SpeedTestPhase.ERROR, SpeedTestPhase.CANCELLED -> "—"
        else -> formatMbps(activeMbps)
    }

    val displayUnit = when (progress.phase) {
        SpeedTestPhase.PING -> "ms RTT"
        else -> "Mbps"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 360.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.16f),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = size.minDimension * 0.068f
                val inset = strokeWidth * 1.15f
                val arcSize = Size(
                    width = size.width - inset * 2f,
                    height = size.width - inset * 2f
                )
                val topLeft = Offset(inset, size.height * 0.08f)
                val startAngle = 140f
                val totalSweep = 260f
                val center = Offset(
                    x = topLeft.x + arcSize.width / 2f,
                    y = topLeft.y + arcSize.height / 2f
                )
                val outerRadius = arcSize.width / 2f

                // Subtle radial instrument glow behind arc
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = if (activeMbps > 0 || progress.phase == SpeedTestPhase.PING) 0.14f else 0.06f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = outerRadius * 1.05f
                    ),
                    radius = outerRadius * 1.05f,
                    center = center
                )

                // Track background arc
                drawArc(
                    color = SlateSurfaceHighest,
                    startAngle = startAngle,
                    sweepAngle = totalSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )

                // Instrument tick marks inside the arc
                val tickCount = 32
                val innerTickRadius = outerRadius - strokeWidth * 0.92f
                for (i in 0..tickCount) {
                    val frac = i.toFloat() / tickCount
                    val angleDeg = startAngle + frac * totalSweep
                    val rad = angleDeg * (PI / 180.0)
                    val isMajor = i % 4 == 0
                    val tickLength = if (isMajor) strokeWidth * 0.42f else strokeWidth * 0.22f
                    val startPt = Offset(
                        x = center.x + (innerTickRadius * cos(rad)).toFloat(),
                        y = center.y + (innerTickRadius * sin(rad)).toFloat()
                    )
                    val endPt = Offset(
                        x = center.x + ((innerTickRadius - tickLength) * cos(rad)).toFloat(),
                        y = center.y + ((innerTickRadius - tickLength) * sin(rad)).toFloat()
                    )
                    val tickActive = frac <= animatedFraction
                    drawLine(
                        color = if (tickActive) accentColor.copy(alpha = 0.85f) else HairlineBorder,
                        start = startPt,
                        end = endPt,
                        strokeWidth = if (isMajor) 2.5.dp.toPx() else 1.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Active glowing arc
                val sweep = totalSweep * animatedFraction
                if (sweep > 0.5f) {
                    // Outer soft bloom
                    drawArc(
                        color = accentColor.copy(alpha = 0.22f),
                        startAngle = startAngle,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth * 1.45f, cap = StrokeCap.Round)
                    )

                    // Primary crisp gradient arc
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                accentColor.copy(alpha = 0.72f),
                                accentColor,
                                accentColor.copy(alpha = 0.95f)
                            ),
                            center = center
                        ),
                        startAngle = startAngle,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )

                    // Luminous tip bead on arc head
                    val tipRad = (startAngle + sweep) * (PI / 180.0)
                    val tipCenter = Offset(
                        x = center.x + (outerRadius * cos(tipRad)).toFloat(),
                        y = center.y + (outerRadius * sin(tipRad)).toFloat()
                    )
                    drawCircle(
                        color = Color.White,
                        radius = strokeWidth * 0.24f,
                        center = tipCenter
                    )
                }
            }

            // Central numerical instrument readout
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 18.dp)
            ) {
                Text(
                    text = phaseText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 1.4.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = accentColor
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = displayValue,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 56.sp,
                    lineHeight = 58.sp,
                    letterSpacing = (-2).sp,
                    color = InkPrimary
                )
                Text(
                    text = displayUnit,
                    style = MaterialTheme.typography.labelMedium,
                    color = InkSecondary
                )

                // Scale ticks footer inside lower opening of the gauge
                Spacer(modifier = Modifier.height(14.dp))
                if (progress.speedSamples.size >= 2 &&
                    (progress.phase == SpeedTestPhase.DOWNLOAD || progress.phase == SpeedTestPhase.UPLOAD)
                ) {
                    LiveWaveformSparkline(
                        samples = progress.speedSamples,
                        accentColor = accentColor,
                        modifier = Modifier
                            .fillMaxWidth(0.56f)
                            .height(28.dp)
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(0.56f),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("0", style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                        Text("100", style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                        Text("1G+", style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                    }
                }
            }
        }
    }
}

@Composable
fun LiveWaveformSparkline(
    samples: List<Float>,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (samples.size < 2) return@Canvas
        val maxVal = (samples.maxOrNull() ?: 1f).coerceAtLeast(1f) * 1.15f
        val stepX = size.width / (samples.size - 1).coerceAtLeast(1)

        val linePath = Path()
        val fillPath = Path()

        samples.forEachIndexed { i, value ->
            val x = i * stepX
            val y = size.height - ((value / maxVal).coerceIn(0f, 1f) * size.height)
            if (i == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, size.height)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(size.width, size.height)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(accentColor.copy(alpha = 0.28f), Color.Transparent)
            )
        )
        drawPath(
            path = linePath,
            color = accentColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}
