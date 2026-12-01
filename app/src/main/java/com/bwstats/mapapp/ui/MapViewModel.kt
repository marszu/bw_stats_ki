package com.bwstats.mapapp.ui

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.bwstats.mapapp.data.CsvParser
import com.bwstats.mapapp.data.CsvRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class MapUiState(
    val datasetName: String = "sample_registry_data.csv (Synthetic)",
    val records: List<CsvRecord> = emptyList(),
    val headers: List<String> = emptyList(),
    val skippedRows: Int = 0,
    val showClusters: Boolean = true,
    val showHeatmap: Boolean = true,
    val selectedCategory: String? = null,
    val selectedRecord: CsvRecord? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val cameraResetToken: Int = 0,
) {
    val categories: List<String>
        get() = records.map { it.category }.filter { it.isNotBlank() }.distinct().sorted()

    val filteredRecords: List<CsvRecord>
        get() = if (selectedCategory == null) {
            records
        } else {
            records.filter { it.category == selectedCategory }
        }
}

class MapViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(MapUiState())
    val uiState: StateFlow<MapUiState> = _uiState.asStateFlow()

    init {
        loadSampleDataset()
    }

    fun loadSampleDataset() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, selectedRecord = null) }
            try {
                val result = withContext(Dispatchers.IO) {
                    getApplication<Application>().assets.open("sample_registry_data.csv").use { stream ->
                        CsvParser.parse(stream)
                    }
                }
                _uiState.update { state ->
                    state.copy(
                        datasetName = "sample_registry_data.csv (Synthetic)",
                        records = result.records,
                        headers = result.headers,
                        skippedRows = result.skippedRows,
                        selectedCategory = null,
                        isLoading = false,
                        cameraResetToken = state.cameraResetToken + 1,
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Failed to load sample CSV: ${e.message}",
                    )
                }
            }
        }
    }

    fun importCsv(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, selectedRecord = null) }
            try {
                val app = getApplication<Application>()
                val displayName = resolveDisplayName(uri) ?: uri.lastPathSegment ?: "imported.csv"
                val result = withContext(Dispatchers.IO) {
                    app.contentResolver.openInputStream(uri)?.use { stream ->
                        CsvParser.parse(stream)
                    } ?: error("Unable to open selected file")
                }

                if (!result.mapping.hasCoordinates) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = "No latitude/longitude columns found in $displayName. " +
                                "Expected headers like lat/latitude and lng/lon/longitude. " +
                                "Found: ${result.headers.joinToString()}",
                        )
                    }
                    return@launch
                }

                _uiState.update { state ->
                    state.copy(
                        datasetName = displayName,
                        records = result.records,
                        headers = result.headers,
                        skippedRows = result.skippedRows,
                        selectedCategory = null,
                        isLoading = false,
                        errorMessage = if (result.records.isEmpty()) {
                            "No valid coordinate rows found in $displayName."
                        } else {
                            null
                        },
                        cameraResetToken = state.cameraResetToken + 1,
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "CSV import error: ${e.message}",
                    )
                }
            }
        }
    }

    fun toggleClusters() {
        _uiState.update { it.copy(showClusters = !it.showClusters) }
    }

    fun toggleHeatmap() {
        _uiState.update { it.copy(showHeatmap = !it.showHeatmap) }
    }

    fun selectCategory(category: String?) {
        _uiState.update {
            it.copy(
                selectedCategory = if (it.selectedCategory == category) null else category,
                selectedRecord = null,
            )
        }
    }

    fun selectRecord(record: CsvRecord?) {
        _uiState.update { it.copy(selectedRecord = record) }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        val resolver = getApplication<Application>().contentResolver
        return resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }
}
