package com.bwstats.mapapp.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bwstats.mapapp.BuildConfig
import com.bwstats.mapapp.data.CsvRecord
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.MapsComposeExperimentalApi
import com.google.maps.android.compose.TileOverlay
import com.google.maps.android.compose.clustering.Clustering
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.heatmaps.HeatmapTileProvider
import kotlinx.coroutines.launch

private val DefaultCenter = LatLng(48.6616, 9.3501) // Baden-Wuerttemberg center

@OptIn(MapsComposeExperimentalApi::class)
@Composable
fun MapScreen(
    viewModel: MapViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(DefaultCenter, 7.5f)
    }

    val csvPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.importCsv(uri)
        }
    }

    LaunchedEffect(uiState.errorMessage) {
        val message = uiState.errorMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.dismissError()
    }

    LaunchedEffect(uiState.cameraResetToken) {
        val records = uiState.records
        if (records.size == 1) {
            cameraPositionState.animate(
                CameraUpdateFactory.newLatLngZoom(records.first().position, 12f)
            )
        } else if (records.size > 1) {
            val bounds = LatLngBounds.builder().apply {
                records.forEach { include(it.position) }
            }.build()
            runCatching {
                cameraPositionState.animate(CameraUpdateFactory.newLatLngBounds(bounds, 120))
            }
        }
    }

    val filteredRecords = uiState.filteredRecords
    val heatmapProvider = remember(filteredRecords) {
        if (filteredRecords.isEmpty()) {
            null
        } else {
            HeatmapTileProvider.Builder()
                .weightedData(filteredRecords.map { it.toWeightedLatLng() })
                .radius(40)
                .opacity(0.75)
                .build()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    csvPickerLauncher.launch(
                        arrayOf(
                            "text/csv",
                            "text/comma-separated-values",
                            "text/plain",
                            "application/csv",
                            "*/*",
                        )
                    )
                },
                icon = { Icon(Icons.Default.UploadFile, contentDescription = null) },
                text = { Text("Import CSV") },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            GoogleMap(
                modifier = Modifier.fillMaxSize(),
                cameraPositionState = cameraPositionState,
                uiSettings = MapUiSettings(
                    zoomControlsEnabled = true,
                    compassEnabled = true,
                    mapToolbarEnabled = false,
                ),
                onMapClick = { viewModel.selectRecord(null) },
            ) {
                if (uiState.showHeatmap && heatmapProvider != null) {
                    key(filteredRecords) {
                        TileOverlay(
                            tileProvider = heatmapProvider,
                            fadeIn = true,
                        )
                    }
                }

                if (uiState.showClusters && filteredRecords.isNotEmpty()) {
                    Clustering(
                        items = filteredRecords,
                        onClusterClick = { cluster ->
                            coroutineScope.launch {
                                val nextZoom = (cameraPositionState.position.zoom + 2f).coerceAtMost(18f)
                                cameraPositionState.animate(
                                    CameraUpdateFactory.newLatLngZoom(cluster.position, nextZoom)
                                )
                            }
                            true
                        },
                        onClusterItemClick = { item ->
                            viewModel.selectRecord(item)
                            false
                        },
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (BuildConfig.MAPS_API_KEY == "DEFAULT_API_KEY" || BuildConfig.MAPS_API_KEY.isBlank()) {
                    ApiKeyMissingBanner()
                }

                DatasetHeaderCard(
                    uiState = uiState,
                    filteredCount = filteredRecords.size,
                    onResetSample = viewModel::loadSampleDataset,
                )

                LayerAndCategoryControls(
                    showClusters = uiState.showClusters,
                    showHeatmap = uiState.showHeatmap,
                    categories = uiState.categories,
                    selectedCategory = uiState.selectedCategory,
                    onToggleClusters = viewModel::toggleClusters,
                    onToggleHeatmap = viewModel::toggleHeatmap,
                    onSelectCategory = viewModel::selectCategory,
                )

                if (uiState.isLoading) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }

            uiState.selectedRecord?.let { record ->
                RecordDetailCard(
                    record = record,
                    onDismiss = { viewModel.selectRecord(null) },
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 84.dp),
                )
            }
        }
    }
}

@Composable
private fun ApiKeyMissingBanner() {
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
                text = "Add MAPS_API_KEY=<your_key> in local.properties to display Google Maps tiles.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
        }
    }
}

@Composable
private fun DatasetHeaderCard(
    uiState: MapUiState,
    filteredCount: Int,
    onResetSample: () -> Unit,
) {
    Card(
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = uiState.datasetName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val skippedText = if (uiState.skippedRows > 0) " • ${uiState.skippedRows} skipped" else ""
                Text(
                    text = "$filteredCount of ${uiState.records.size} mapped points$skippedText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onResetSample) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Load sample dataset",
                )
            }
        }
    }
}

@Composable
private fun LayerAndCategoryControls(
    showClusters: Boolean,
    showHeatmap: Boolean,
    categories: List<String>,
    selectedCategory: String?,
    onToggleClusters: () -> Unit,
    onToggleHeatmap: () -> Unit,
    onSelectCategory: (String?) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(
            selected = showClusters,
            onClick = onToggleClusters,
            label = { Text("Clusters") },
            leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null) },
        )
        FilterChip(
            selected = showHeatmap,
            onClick = onToggleHeatmap,
            label = { Text("Heatmap") },
            leadingIcon = { Icon(Icons.Default.Layers, contentDescription = null) },
        )
        categories.forEach { category ->
            FilterChip(
                selected = selectedCategory == category,
                onClick = { onSelectCategory(category) },
                label = { Text(category) },
            )
        }
    }
}

@Composable
private fun RecordDetailCard(
    record: CsvRecord,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = record.label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = record.snippet,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close details")
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            record.attributes.entries.take(6).forEach { (key, value) ->
                Text(
                    text = "$key: $value",
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
