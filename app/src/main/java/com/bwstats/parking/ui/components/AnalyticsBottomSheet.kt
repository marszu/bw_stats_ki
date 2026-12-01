package com.bwstats.parking.ui.components

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bwstats.parking.domain.model.GarageCatchmentSummary
import com.bwstats.parking.domain.model.OccupancyTier
import com.bwstats.parking.domain.model.ParkingAnalyticsSnapshot
import com.bwstats.parking.domain.model.ZoneSummary
import com.bwstats.parking.ui.theme.toColor
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyticsBottomSheet(
    analytics: ParkingAnalyticsSnapshot,
    garageSourceLabel: String,
    segmentSourceLabel: String,
    onSelectZone: (String) -> Unit,
    onSelectGarage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf("Overview", "Zones (${analytics.zoneSummaries.size})", "Garages (${analytics.garageSummaries.size})")

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = "Parking Analytics • ${analytics.catchmentRadiusMeters}m Catchment",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title, maxLines = 1) },
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            when (selectedTab) {
                0 -> OverviewTab(
                    analytics = analytics,
                    garageSourceLabel = garageSourceLabel,
                    segmentSourceLabel = segmentSourceLabel,
                )
                1 -> ZonesTab(
                    zones = analytics.zoneSummaries,
                    onSelectZone = onSelectZone,
                )
                2 -> GaragesTab(
                    garages = analytics.garageSummaries,
                    radiusMeters = analytics.catchmentRadiusMeters,
                    onSelectGarage = onSelectGarage,
                )
            }
        }
    }
}

@Composable
private fun OverviewTab(
    analytics: ParkingAnalyticsSnapshot,
    garageSourceLabel: String,
    segmentSourceLabel: String,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            KpiCard(
                label = "On-Street (22:00)",
                value = "${analytics.totalStreetCapacity}",
                detail = "${analytics.surveyedSegmentCount} surveyed segs",
                modifier = Modifier.weight(1f),
            )
            KpiCard(
                label = "Off-Street Garages",
                value = "${analytics.totalGarageCapacity}",
                detail = "${analytics.garageSummaries.size} Parkbauten",
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            KpiCard(
                label = "Avg Occupancy",
                value = analytics.avgOccupancyPct?.let { "${it.roundToInt()}%" } ?: "—",
                detail = "${analytics.saturatedCount} ≥85% • ${analytics.overloadedCount} >100%",
                modifier = Modifier.weight(1f),
            )
            KpiCard(
                label = "Underserved ≥85%",
                value = "${analytics.underservedSaturatedCount}",
                detail = "> ${analytics.catchmentRadiusMeters}m from garage",
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Occupancy Color Legend",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
        )
        OccupancyTier.entries.forEach { tier ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(tier.toColor()),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = tier.label, style = MaterialTheme.typography.bodySmall)
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
        Text(
            text = "Active files: $garageSourceLabel • $segmentSourceLabel",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun KpiCard(
    label: String,
    value: String,
    detail: String,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(text = label, style = MaterialTheme.typography.labelMedium)
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ZonesTab(
    zones: List<ZoneSummary>,
    onSelectZone: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .height(340.dp),
    ) {
        items(zones, key = { it.zone }) { zone ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectZone(zone.zone) }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Zone ${zone.zone}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    val details = if (zone.surveyedSegments > 0) {
                        "${zone.totalStreetCapacity} spaces • ${zone.saturatedCount} ≥85% • " +
                            "${zone.overloadedCount} >100% • ${zone.underservedSaturatedCount} underserved"
                    } else {
                        "${zone.totalSegments} segments (no 22:00 survey data)"
                    }
                    Text(
                        text = details,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = zone.avgOccupancyPct?.let { "${it.roundToInt()}%" } ?: "No data",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
            HorizontalDivider()
        }
    }
}

@Composable
private fun GaragesTab(
    garages: List<GarageCatchmentSummary>,
    radiusMeters: Int,
    onSelectGarage: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .height(340.dp),
    ) {
        items(garages, key = { it.garage.id }) { summary ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectGarage(summary.garage.id) }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = summary.garage.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Within ${radiusMeters}m: ${summary.withinCatchmentSegmentsCount} segs • " +
                            "${summary.saturatedInCatchmentCount} ≥85% • " +
                            "${summary.overloadedInCatchmentCount} >100% • " +
                            "~${"%.1f".format(summary.estimatedOverflowInCatchment)} overflow",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "P ${summary.garage.totalCapacity}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
            HorizontalDivider()
        }
    }
}
