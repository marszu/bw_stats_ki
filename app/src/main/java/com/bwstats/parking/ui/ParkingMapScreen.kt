package com.bwstats.parking.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bwstats.parking.BuildConfig
import com.bwstats.parking.domain.model.OccupancyTier
import com.bwstats.parking.ui.components.AnalyticsBottomSheet
import com.bwstats.parking.ui.components.GarageDetailCard
import com.bwstats.parking.ui.components.MapLayerControls
import com.bwstats.parking.ui.components.SegmentDetailCard
import com.bwstats.parking.ui.theme.ParkingColors
import com.bwstats.parking.ui.theme.toColor
import com.bwstats.parking.ui.theme.toLatLng
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.Dash
import com.google.android.gms.maps.model.Gap
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.Circle
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.TileOverlay
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.heatmaps.HeatmapTileProvider
import com.google.maps.android.heatmaps.WeightedLatLng

private val BadCannstattCenter = LatLng(48.8045, 9.2210)
private val ConnectorDashPattern = listOf(Dash(18f), Gap(10f))

@Composable
fun ParkingMapScreen(
    viewModel: ParkingMapViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(BadCannstattCenter, 14.2f)
    }

    val geoJsonPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.importGeoJson(uri)
        }
    }

    LaunchedEffect(uiState.statusMessage) {
        val message = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.dismissStatusMessage()
    }

    LaunchedEffect(uiState.cameraFocusRequest?.token) {
        val req = uiState.cameraFocusRequest ?: return@LaunchedEffect
        if (req.points.size == 1) {
            cameraPositionState.animate(
                CameraUpdateFactory.newLatLngZoom(req.points.first().toLatLng(), req.zoom ?: 15.5f)
            )
        } else if (req.points.size > 1) {
            val bounds = LatLngBounds.builder().apply {
                req.points.forEach { include(it.toLatLng()) }
            }.build()
            runCatching {
                cameraPositionState.animate(CameraUpdateFactory.newLatLngBounds(bounds, 110))
            }
        }
    }

    val visibleMatches = uiState.visibleMatches
    val heatmapProvider = remember(visibleMatches, uiState.showHeatmap) {
        if (!uiState.showHeatmap) {
            null
        } else {
            val weighted = visibleMatches.mapNotNull { match ->
                val seg = match.segment
                if (!seg.hasSurveyData) return@mapNotNull null
                val weight = if (seg.overflowCars > 0.0) {
                    seg.estimatedParked + seg.overflowCars * 3.0
                } else {
                    seg.estimatedParked
                }.coerceAtLeast(0.5)
                WeightedLatLng(seg.representativePoint.toLatLng(), weight)
            }
            if (weighted.isEmpty()) {
                null
            } else {
                HeatmapTileProvider.Builder()
                    .weightedData(weighted)
                    .radius(38)
                    .opacity(0.65)
                    .build()
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            if (uiState.selectedSegmentMatch == null && uiState.selectedGarageSummary == null) {
                ExtendedFloatingActionButton(
                    onClick = { viewModel.setAnalyticsSheetVisible(true) },
                    icon = { Icon(Icons.Default.Analytics, contentDescription = null) },
                    text = { Text("Analytics") },
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            GoogleMap(
                modifier = Modifier.fillMaxSize(),
                cameraPositionState = cameraPositionState,
                uiSettings = MapUiSettings(
                    zoomControlsEnabled = true,
                    compassEnabled = true,
                    mapToolbarEnabled = false,
                ),
                onMapClick = { viewModel.clearSelection() },
            ) {
                // 1. Optional Demand Heatmap Overlay
                if (uiState.showHeatmap && heatmapProvider != null) {
                    key(visibleMatches) {
                        TileOverlay(
                            tileProvider = heatmapProvider,
                            fadeIn = true,
                        )
                    }
                }

                // 2. Garage Walking-Radius Catchment Circles
                if (uiState.showCatchmentRings) {
                    uiState.garages.forEach { garage ->
                        val isSelectedGarage = uiState.selectedGarageId == garage.id
                        Circle(
                            center = garage.location.toLatLng(),
                            radius = uiState.catchmentRadiusMeters.toDouble(),
                            strokeColor = if (isSelectedGarage) {
                                ParkingColors.Highlight
                            } else {
                                ParkingColors.CatchmentStroke.copy(alpha = 0.55f)
                            },
                            strokeWidth = if (isSelectedGarage) 4f else 2f,
                            fillColor = if (isSelectedGarage) {
                                ParkingColors.Highlight.copy(alpha = 0.16f)
                            } else {
                                ParkingColors.CatchmentFill
                            },
                            zIndex = 1f,
                        )
                    }
                }

                // 3. Color-Coded On-Street Parking Polylines
                visibleMatches.forEach { match ->
                    val seg = match.segment
                    val isSelectedSeg = uiState.selectedSegmentId == seg.id
                    val isMatchedToSelectedGarage = uiState.selectedGarageId != null &&
                        match.nearestGarage?.id == uiState.selectedGarageId &&
                        match.withinCatchment

                    val color = when {
                        isSelectedSeg -> ParkingColors.Highlight
                        else -> seg.occupancyTier.toColor()
                    }
                    val width = when {
                        isSelectedSeg -> 13f
                        isMatchedToSelectedGarage -> 10f
                        seg.occupancyTier == OccupancyTier.OVERLOADED -> 9.5f
                        seg.occupancyTier == OccupancyTier.HIGH -> 7.5f
                        seg.occupancyTier == OccupancyTier.NO_DATA -> 4.5f
                        else -> 6.5f
                    }
                    val zIndex = when {
                        isSelectedSeg -> 5f
                        seg.occupancyTier == OccupancyTier.OVERLOADED -> 3.5f
                        seg.occupancyTier == OccupancyTier.HIGH -> 3f
                        else -> 2f
                    }

                    seg.polylines.forEach { line ->
                        Polyline(
                            points = line.map { it.toLatLng() },
                            color = color,
                            width = width,
                            clickable = true,
                            zIndex = zIndex,
                            onClick = { viewModel.selectSegment(seg.id) },
                        )
                    }
                }

                // 4. Nearest-Garage Match Connectors (for selected segment or overloaded segments)
                if (uiState.showConnectors) {
                    val connectorMatches = buildList {
                        uiState.selectedSegmentMatch?.let { add(it) }
                        if (uiState.selectedSegmentMatch == null) {
                            visibleMatches
                                .filter { it.segment.occupancyTier == OccupancyTier.OVERLOADED }
                                .forEach { add(it) }
                        }
                    }

                    connectorMatches.forEach { match ->
                        val garage = match.nearestGarage ?: return@forEach
                        Polyline(
                            points = listOf(
                                match.closestPointOnSegment.toLatLng(),
                                garage.location.toLatLng(),
                            ),
                            color = ParkingColors.ConnectorLine,
                            width = if (uiState.selectedSegmentId == match.segment.id) 6f else 4f,
                            pattern = ConnectorDashPattern,
                            zIndex = 4f,
                        )
                    }
                }

                // 5. Off-Street Parking Garage Markers (Parkbauten)
                uiState.garages.forEach { garage ->
                    val isSelected = uiState.selectedGarageId == garage.id
                    val markerState = remember(garage.id, garage.location) {
                        MarkerState(position = garage.location.toLatLng())
                    }
                    Marker(
                        state = markerState,
                        title = garage.name,
                        snippet = "Capacity: ${garage.totalCapacity} spaces",
                        icon = BitmapDescriptorFactory.defaultMarker(
                            if (isSelected) BitmapDescriptorFactory.HUE_AZURE else BitmapDescriptorFactory.HUE_BLUE
                        ),
                        zIndex = if (isSelected) 7f else 6f,
                        onClick = {
                            viewModel.selectGarage(garage.id)
                            false
                        },
                    )
                }
            }

            // Top Floating Controls HUD
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (BuildConfig.MAPS_API_KEY == "DEFAULT_API_KEY" || BuildConfig.MAPS_API_KEY.isBlank()) {
                    ApiKeyBanner()
                }

                MapLayerControls(
                    uiState = uiState,
                    visibleSegmentCount = visibleMatches.size,
                    onSelectRadius = viewModel::setCatchmentRadius,
                    onSelectOccupancyFilter = viewModel::setOccupancyFilter,
                    onSelectZone = { zone -> viewModel.selectZone(zone, zoomToZone = false) },
                    onToggleCatchmentRings = viewModel::toggleCatchmentRings,
                    onToggleConnectors = viewModel::toggleConnectors,
                    onToggleHeatmap = viewModel::toggleHeatmap,
                    onToggleNoData = viewModel::toggleNoDataSegments,
                    onOpenAnalytics = { viewModel.setAnalyticsSheetVisible(true) },
                    onImportGeoJson = {
                        geoJsonPickerLauncher.launch(
                            arrayOf(
                                "application/geo+json",
                                "application/json",
                                "text/plain",
                                "*/*",
                            )
                        )
                    },
                    onResetDatasets = viewModel::loadBundledDatasets,
                )

                if (uiState.isLoading) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }

            // Bottom Selection Cards
            uiState.selectedSegmentMatch?.let { match ->
                SegmentDetailCard(
                    match = match,
                    catchmentRadiusMeters = uiState.catchmentRadiusMeters,
                    onFocusGarage = { garageId -> viewModel.selectGarage(garageId, focusOnMap = true) },
                    onDismiss = viewModel::clearSelection,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(12.dp),
                )
            }

            uiState.selectedGarageSummary?.let { summary ->
                GarageDetailCard(
                    summary = summary,
                    catchmentRadiusMeters = uiState.catchmentRadiusMeters,
                    onDismiss = viewModel::clearSelection,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(12.dp),
                )
            }
        }
    }

    val analytics = uiState.analytics
    if (uiState.showAnalyticsSheet && analytics != null) {
        AnalyticsBottomSheet(
            analytics = analytics,
            garageSourceLabel = uiState.garageSourceLabel,
            segmentSourceLabel = uiState.segmentSourceLabel,
            onSelectZone = { zone -> viewModel.selectZone(zone, zoomToZone = true) },
            onSelectGarage = { garageId -> viewModel.selectGarage(garageId, focusOnMap = true) },
            onDismiss = { viewModel.setAnalyticsSheetVisible(false) },
        )
    }
}

@Composable
private fun ApiKeyBanner() {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = MaterialTheme.shapes.medium,
        tonalElevation = 4.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Set MAPS_API_KEY=<your_key> in local.properties to display Google Maps tiles.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
        }
    }
}
