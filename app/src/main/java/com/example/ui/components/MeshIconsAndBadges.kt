package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bed
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Deck
import androidx.compose.material.icons.rounded.DoorFront
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Stairs
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.RoomIconKey
import com.example.network.SignalQuality
import com.example.ui.model.CoverageTier
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.PulseCyan
import com.example.ui.theme.SignalFair
import com.example.ui.theme.SignalGood
import com.example.ui.theme.SignalOptimal
import com.example.ui.theme.SignalWeak
import com.example.ui.theme.SlateSurfaceHighest

fun RoomIconKey.iconVector(): ImageVector = when (this) {
    RoomIconKey.ROUTER -> Icons.Rounded.Router
    RoomIconKey.LIVING -> Icons.Rounded.Weekend
    RoomIconKey.OFFICE -> Icons.Rounded.Computer
    RoomIconKey.BEDROOM -> Icons.Rounded.Bed
    RoomIconKey.KITCHEN -> Icons.Rounded.Kitchen
    RoomIconKey.HALLWAY -> Icons.Rounded.DoorFront
    RoomIconKey.BASEMENT -> Icons.Rounded.Stairs
    RoomIconKey.PATIO -> Icons.Rounded.Deck
}

fun CoverageTier.accentColor(): Color = when (this) {
    CoverageTier.OPTIMAL -> SignalOptimal
    CoverageTier.STRONG -> SignalGood
    CoverageTier.FAIR -> SignalFair
    CoverageTier.DEAD_ZONE -> SignalWeak
    CoverageTier.UNTESTED -> InkTertiary
}

fun SignalQuality.accentColor(): Color = when (this) {
    SignalQuality.OPTIMAL -> SignalOptimal
    SignalQuality.STRONG -> PulseCyan
    SignalQuality.FAIR -> SignalFair
    SignalQuality.WEAK -> SignalWeak
    SignalQuality.UNKNOWN -> InkTertiary
}

@Composable
fun CoverageTierBadge(
    tier: CoverageTier,
    modifier: Modifier = Modifier
) {
    val accent = tier.accentColor()
    Row(
        modifier = modifier
            .background(accent.copy(alpha = 0.14f), RoundedCornerShape(999.dp))
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(accent, CircleShape)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = tier.label,
            style = MaterialTheme.typography.labelSmall,
            color = accent
        )
    }
}

@Composable
fun SignalBarsMeter(
    bars: Int,
    activeColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    contentDescriptionText: String = "Signal strength"
) {
    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = contentDescriptionText }
    ) {
        val barCount = 4
        val gap = this.size.width * 0.12f
        val barWidth = (this.size.width - gap * (barCount - 1)) / barCount
        for (i in 0 until barCount) {
            val heightFraction = 0.30f + (i * 0.233f)
            val barHeight = this.size.height * heightFraction
            val left = i * (barWidth + gap)
            val top = this.size.height - barHeight
            drawRoundRect(
                color = if (i < bars) activeColor else SlateSurfaceHighest,
                topLeft = Offset(left, top),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth * 0.35f, barWidth * 0.35f)
            )
        }
    }
}

@Composable
fun BandBadge(
    bandLabel: String,
    modifier: Modifier = Modifier
) {
    if (bandLabel == "—") return
    val color = when (bandLabel) {
        "6 GHz" -> PulseCyan
        "5 GHz" -> SignalGood
        "2.4 GHz" -> SignalFair
        else -> InkTertiary
    }
    Box(
        modifier = modifier
            .background(color.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
            .border(1.dp, HairlineBorder, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = bandLabel,
            style = MaterialTheme.typography.labelSmall,
            color = color
        )
    }
}
