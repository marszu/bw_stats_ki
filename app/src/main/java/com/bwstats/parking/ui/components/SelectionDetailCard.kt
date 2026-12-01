package com.bwstats.parking.ui.components

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalParking
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bwstats.parking.domain.model.GarageCatchmentSummary
import com.bwstats.parking.domain.model.SegmentGarageMatch
import com.bwstats.parking.ui.theme.ParkingColors
import com.bwstats.parking.ui.theme.toColor
import kotlin.math.roundToInt

@Composable
fun SegmentDetailCard(
    match: SegmentGarageMatch,
    catchmentRadiusMeters: Int,
    onFocusGarage: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val seg = match.segment
    Card(
        modifier = modifier,
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(seg.occupancyTier.toColor()),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Segment ${seg.id} • Zone ${seg.zone}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    val occupancySummary = if (seg.hasSurveyData) {
                        val occ = seg.occupancyPct22h!!.roundToInt()
                        val overflowText = if (seg.overflowCars > 0.0) {
                            " • ~${"%.1f".format(seg.overflowCars)} overflow cars"
                        } else {
                            ""
                        }
                        "22:00: $occ% occupied (${seg.capacity22h} spaces)$overflowText"
                    } else {
                        "No 22:00 survey data for zone ${seg.zone}"
                    }
                    Text(
                        text = occupancySummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Dismiss")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            val garage = match.nearestGarage
            if (garage != null) {
                val distM = match.distanceMeters.roundToInt()
                val statusLabel = if (match.withinCatchment) {
                    "Within ${catchmentRadiusMeters}m catchment"
                } else {
                    "Outside ${catchmentRadiusMeters}m catchment"
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Nearest garage: ${garage.name}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "${distM}m (~${match.estimatedWalkMinutes} min walk) • $statusLabel • Cap ${garage.totalCapacity}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (match.isUnderservedSaturated) {
                                ParkingColors.Overloaded
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    AssistChip(
                        onClick = { onFocusGarage(garage.id) },
                        label = { Text("Garage") },
                        leadingIcon = { Icon(Icons.Default.LocalParking, contentDescription = null) },
                    )
                }
            }
        }
    }
}

@Composable
fun GarageDetailCard(
    summary: GarageCatchmentSummary,
    catchmentRadiusMeters: Int,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val garage = summary.garage
    Card(
        modifier = modifier,
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Default.LocalParking,
                    contentDescription = null,
                    tint = ParkingColors.GarageAccent,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = garage.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Off-street capacity: ${garage.totalCapacity} spaces",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Dismiss")
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Within ${catchmentRadiusMeters}m catchment: ${summary.withinCatchmentSegmentsCount} street segments " +
                    "(${summary.streetCapacityInCatchment} street spaces)",
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                text = "High demand (≥85%): ${summary.saturatedInCatchmentCount} segments • " +
                    "Overloaded (>100%): ${summary.overloadedInCatchmentCount} • " +
                    "Est. overflow: ~${"%.1f".format(summary.estimatedOverflowInCatchment)} cars",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
