package com.bwstats.parking.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.bwstats.parking.data.ParkingRepository
import com.bwstats.parking.domain.matching.SpatialMatchingEngine
import com.bwstats.parking.domain.model.GarageCatchmentSummary
import com.bwstats.parking.domain.model.GeoPoint
import com.bwstats.parking.domain.model.OccupancyTier
import com.bwstats.parking.domain.model.ParkingAnalyticsSnapshot
import com.bwstats.parking.domain.model.ParkingGarage
import com.bwstats.parking.domain.model.SegmentGarageMatch
import com.bwstats.parking.domain.model.StreetSegment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class OccupancyFilter(val label: String) {
    ALL("All"),
    SATURATED_85_PLUS("≥ 85%"),
    OVERLOADED_100_PLUS("> 100%"),
    UNDERSERVED_ONLY("Underserved"),
}

data class CameraFocusRequest(
    val token: Int,
    val points: List<GeoPoint>,
    val zoom: Float? = null,
)

data class ParkingMapUiState(
    val garages: List<ParkingGarage> = emptyList(),
    val segments: List<StreetSegment> = emptyList(),
    val garageSourceLabel: String = ParkingRepository.DEFAULT_GARAGES_ASSET,
    val segmentSourceLabel: String = ParkingRepository.DEFAULT_SEGMENTS_ASSET,
    val catchmentRadiusMeters: Int = 300,
    val selectedZone: String? = null,
    val occupancyFilter: OccupancyFilter = OccupancyFilter.ALL,
    val showNoDataSegments: Boolean = true,
    val showCatchmentRings: Boolean = true,
    val showConnectors: Boolean = true,
    val showHeatmap: Boolean = false,
    val analytics: ParkingAnalyticsSnapshot? = null,
    val selectedSegmentId: String? = null,
    val selectedGarageId: String? = null,
    val showAnalyticsSheet: Boolean = false,
    val isLoading: Boolean = true,
    val statusMessage: String? = null,
    val cameraFocusRequest: CameraFocusRequest? = null,
) {
    val availableZones: List<String>
        get() = analytics?.zoneSummaries?.map { it.zone }.orEmpty()

    val visibleMatches: List<SegmentGarageMatch>
        get() {
            val all = analytics?.matches.orEmpty()
            return all.filter { match ->
                if (selectedZone != null && match.segment.zone != selectedZone) return@filter false
                if (!showNoDataSegments && !match.segment.hasSurveyData) return@filter false
                when (occupancyFilter) {
                    OccupancyFilter.ALL -> true
                    OccupancyFilter.SATURATED_85_PLUS -> match.segment.isSaturated
                    OccupancyFilter.OVERLOADED_100_PLUS -> match.segment.occupancyTier == OccupancyTier.OVERLOADED
                    OccupancyFilter.UNDERSERVED_ONLY -> match.isUnderservedSaturated
                }
            }
        }

    val selectedSegmentMatch: SegmentGarageMatch?
        get() = selectedSegmentId?.let { id ->
            analytics?.matches?.firstOrNull { it.segment.id == id }
        }

    val selectedGarageSummary: GarageCatchmentSummary?
        get() = selectedGarageId?.let { id ->
            analytics?.garageSummaries?.firstOrNull { it.garage.id == id }
        }
}

class ParkingMapViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ParkingRepository(application)
    private val _uiState = MutableStateFlow(ParkingMapUiState())
    val uiState: StateFlow<ParkingMapUiState> = _uiState.asStateFlow()

    private var cameraToken = 0

    init {
        loadBundledDatasets()
    }

    fun loadBundledDatasets() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, statusMessage = null) }
            try {
                val loaded = repository.loadBundledBadCannstatt()
                val radius = _uiState.value.catchmentRadiusMeters
                val snapshot = withContext(Dispatchers.Default) {
                    SpatialMatchingEngine.analyze(loaded.garages, loaded.segments, radius)
                }
                val focusPoints = loaded.garages.map { it.location } +
                    loaded.segments.map { it.representativePoint }
                _uiState.update { state ->
                    state.copy(
                        garages = loaded.garages,
                        segments = loaded.segments,
                        garageSourceLabel = loaded.garageSourceLabel,
                        segmentSourceLabel = loaded.segmentSourceLabel,
                        analytics = snapshot,
                        selectedZone = null,
                        occupancyFilter = OccupancyFilter.ALL,
                        selectedSegmentId = null,
                        selectedGarageId = null,
                        isLoading = false,
                        cameraFocusRequest = CameraFocusRequest(++cameraToken, focusPoints),
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        statusMessage = "Failed to load bundled GeoJSON: ${e.message}",
                    )
                }
            }
        }
    }

    fun importGeoJson(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, statusMessage = null) }
            try {
                val (fileName, parsed) = repository.importGeoJson(uri)
                if (parsed.garages.isEmpty() && parsed.segments.isEmpty()) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            statusMessage = "No Point or LineString features found in $fileName.",
                        )
                    }
                    return@launch
                }

                val current = _uiState.value
                val newGarages = if (parsed.garages.isNotEmpty()) parsed.garages else current.garages
                val newSegments = if (parsed.segments.isNotEmpty()) parsed.segments else current.segments
                val newGarageLabel = if (parsed.garages.isNotEmpty()) fileName else current.garageSourceLabel
                val newSegmentLabel = if (parsed.segments.isNotEmpty()) fileName else current.segmentSourceLabel

                val snapshot = withContext(Dispatchers.Default) {
                    SpatialMatchingEngine.analyze(newGarages, newSegments, current.catchmentRadiusMeters)
                }

                val importedParts = buildList {
                    if (parsed.garages.isNotEmpty()) add("${parsed.garages.size} garages")
                    if (parsed.segments.isNotEmpty()) add("${parsed.segments.size} street segments")
                }.joinToString(" & ")
                val crsNote = if (parsed.reprojectedFromWebMercator) " (reprojected EPSG:3857 → WGS84)" else ""
                val focusPoints = (if (parsed.segments.isNotEmpty()) parsed.segments.map { it.representativePoint } else emptyList()) +
                    (if (parsed.garages.isNotEmpty()) parsed.garages.map { it.location } else emptyList())

                _uiState.update { state ->
                    state.copy(
                        garages = newGarages,
                        segments = newSegments,
                        garageSourceLabel = newGarageLabel,
                        segmentSourceLabel = newSegmentLabel,
                        analytics = snapshot,
                        selectedSegmentId = null,
                        selectedGarageId = null,
                        isLoading = false,
                        statusMessage = "Imported $importedParts from $fileName$crsNote",
                        cameraFocusRequest = focusPoints.takeIf { it.isNotEmpty() }
                            ?.let { CameraFocusRequest(++cameraToken, it) },
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        statusMessage = "GeoJSON import failed: ${e.message}",
                    )
                }
            }
        }
    }

    fun setCatchmentRadius(radiusMeters: Int) {
        if (_uiState.value.catchmentRadiusMeters == radiusMeters) return
        viewModelScope.launch {
            val state = _uiState.value
            val snapshot = withContext(Dispatchers.Default) {
                SpatialMatchingEngine.analyze(state.garages, state.segments, radiusMeters)
            }
            _uiState.update {
                it.copy(
                    catchmentRadiusMeters = radiusMeters,
                    analytics = snapshot,
                )
            }
        }
    }

    fun selectZone(zone: String?, zoomToZone: Boolean = false) {
        val nextZone = if (!zoomToZone && _uiState.value.selectedZone == zone) null else zone
        val focus = if (zoomToZone && nextZone != null) {
            val pts = _uiState.value.segments
                .filter { it.zone == nextZone }
                .map { it.representativePoint }
            pts.takeIf { it.isNotEmpty() }?.let { CameraFocusRequest(++cameraToken, it) }
        } else {
            null
        }
        _uiState.update {
            it.copy(
                selectedZone = nextZone,
                selectedSegmentId = null,
                showAnalyticsSheet = if (zoomToZone) false else it.showAnalyticsSheet,
                cameraFocusRequest = focus ?: it.cameraFocusRequest,
            )
        }
    }

    fun setOccupancyFilter(filter: OccupancyFilter) {
        _uiState.update {
            it.copy(
                occupancyFilter = filter,
                selectedSegmentId = null,
            )
        }
    }

    fun toggleNoDataSegments() {
        _uiState.update { it.copy(showNoDataSegments = !it.showNoDataSegments) }
    }

    fun toggleCatchmentRings() {
        _uiState.update { it.copy(showCatchmentRings = !it.showCatchmentRings) }
    }

    fun toggleConnectors() {
        _uiState.update { it.copy(showConnectors = !it.showConnectors) }
    }

    fun toggleHeatmap() {
        _uiState.update { it.copy(showHeatmap = !it.showHeatmap) }
    }

    fun selectSegment(segmentId: String?) {
        _uiState.update {
            it.copy(
                selectedSegmentId = segmentId,
                selectedGarageId = null,
            )
        }
    }

    fun selectGarage(garageId: String?, focusOnMap: Boolean = false) {
        val garage = _uiState.value.garages.firstOrNull { it.id == garageId }
        val focus = if (focusOnMap && garage != null) {
            CameraFocusRequest(++cameraToken, listOf(garage.location), zoom = 15.8f)
        } else {
            null
        }
        _uiState.update {
            it.copy(
                selectedGarageId = garageId,
                selectedSegmentId = null,
                showAnalyticsSheet = if (focusOnMap) false else it.showAnalyticsSheet,
                cameraFocusRequest = focus ?: it.cameraFocusRequest,
            )
        }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedSegmentId = null, selectedGarageId = null) }
    }

    fun setAnalyticsSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showAnalyticsSheet = visible) }
    }

    fun dismissStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }
}
