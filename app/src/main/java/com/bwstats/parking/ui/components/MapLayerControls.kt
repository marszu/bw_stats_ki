package com.bwstats.parking.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bwstats.parking.ui.OccupancyFilter
import com.bwstats.parking.ui.ParkingMapUiState

private val RadiusOptionsMeters = listOf(200, 300, 500, 750)

@Composable
fun MapLayerControls(
    uiState: ParkingMapUiState,
    visibleSegmentCount: Int,
    onSelectRadius: (Int) -> Unit,
    onSelectOccupancyFilter: (OccupancyFilter) -> Unit,
    onSelectZone: (String?) -> Unit,
    onToggleCatchmentRings: () -> Unit,
    onToggleConnectors: () -> Unit,
    onToggleHeatmap: () -> Unit,
    onToggleNoData: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onImportGeoJson: () -> Unit,
    onResetDatasets: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Card(
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Parkraum Bad Cannstatt (22:00)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val analytics = uiState.analytics
                    val subtitle = if (analytics != null) {
                        "$visibleSegmentCount/${uiState.segments.size} streets • " +
                            "${uiState.garages.size} garages (${analytics.totalGarageCapacity} spaces) • " +
                            "${analytics.underservedSaturatedCount} underserved"
                    } else {
                        "Loading GeoJSON layers..."
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onOpenAnalytics) {
                    Icon(Icons.Default.Analytics, contentDescription = "Open analytics sheet")
                }
                IconButton(onClick = onImportGeoJson) {
                    Icon(Icons.Default.UploadFile, contentDescription = "Import GeoJSON")
                }
                IconButton(onClick = onResetDatasets) {
                    Icon(Icons.Default.Refresh, contentDescription = "Reset Bad Cannstatt data")
                }
            }
        }

        // Row 1: Occupancy filters + Catchment radius
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OccupancyFilter.entries.forEach { filter ->
                FilterChip(
                    selected = uiState.occupancyFilter == filter,
                    onClick = { onSelectOccupancyFilter(filter) },
                    label = { Text(filter.label) },
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            RadiusOptionsMeters.forEach { radius ->
                FilterChip(
                    selected = uiState.catchmentRadiusMeters == radius,
                    onClick = { onSelectRadius(radius) },
                    label = { Text("${radius}m") },
                )
            }
        }

        // Row 2: Map layer toggles + Zone chips (Ca1-Ca8)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FilterChip(
                selected = uiState.showCatchmentRings,
                onClick = onToggleCatchmentRings,
                label = { Text("Catchment") },
                leadingIcon = { Icon(Icons.Default.TrackChanges, contentDescription = null) },
            )
            FilterChip(
                selected = uiState.showConnectors,
                onClick = onToggleConnectors,
                label = { Text("Matches") },
                leadingIcon = { Icon(Icons.Default.Timeline, contentDescription = null) },
            )
            FilterChip(
                selected = uiState.showHeatmap,
                onClick = onToggleHeatmap,
                label = { Text("Heatmap") },
                leadingIcon = { Icon(Icons.Default.Layers, contentDescription = null) },
            )
            FilterChip(
                selected = uiState.showNoDataSegments,
                onClick = onToggleNoData,
                label = { Text("Unsurveyed") },
                leadingIcon = { Icon(Icons.Default.VisibilityOff, contentDescription = null) },
            )
            Spacer(modifier = Modifier.width(4.dp))
            FilterChip(
                selected = uiState.selectedZone == null,
                onClick = { onSelectZone(null) },
                label = { Text("All Zones") },
            )
            uiState.availableZones.forEach { zone ->
                FilterChip(
                    selected = uiState.selectedZone == zone,
                    onClick = { onSelectZone(zone) },
                    label = { Text(zone) },
                )
            }
        }
    }
}
