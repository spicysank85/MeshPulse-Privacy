package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.model.MeshPointSummary
import com.example.ui.model.formatMbps
import com.example.ui.theme.DownloadSky
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceHighest
import com.example.ui.theme.UploadAmber

@Composable
fun ThroughputComparisonChart(
    summaries: List<MeshPointSummary>,
    modifier: Modifier = Modifier
) {
    val tested = summaries.filter { it.latestResult != null }
    if (tested.isEmpty()) return

    val maxSpeed = tested
        .maxOf { maxOf(it.latestResult?.downloadMbps ?: 0.0, it.latestResult?.uploadMbps ?: 0.0) }
        .coerceAtLeast(10.0)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(SlateSurface)
            .border(1.dp, HairlineBorder, RoundedCornerShape(20.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.compare_throughput_chart),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = InkPrimary
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendDot(color = DownloadSky, label = "Down")
                LegendDot(color = UploadAmber, label = "Up")
            }
        }

        tested.forEach { summary ->
            val result = summary.latestResult ?: return@forEach
            val dlFraction = (result.downloadMbps / maxSpeed).toFloat().coerceIn(0.03f, 1f)
            val ulFraction = (result.uploadMbps / maxSpeed).toFloat().coerceIn(0.03f, 1f)

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = summary.point.name,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${formatMbps(result.downloadMbps)} / ${formatMbps(result.uploadMbps)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkSecondary
                    )
                }

                // Download bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(SlateSurfaceHighest)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(dlFraction)
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(DownloadSky)
                    )
                }

                // Upload bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(SlateSurfaceHighest)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(ulFraction)
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(UploadAmber)
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendDot(
    color: androidx.compose.ui.graphics.Color,
    label: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, CircleShape)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = InkSecondary
        )
    }
}
