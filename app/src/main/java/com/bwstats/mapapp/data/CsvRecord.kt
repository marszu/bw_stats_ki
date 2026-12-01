package com.bwstats.mapapp.data

import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.clustering.ClusterItem
import com.google.maps.android.heatmaps.WeightedLatLng

/**
 * Flexible representation of a single geo-referenced CSV row.
 * Implements [ClusterItem] so records can be rendered directly with Google Maps clustering,
 * and converts to [WeightedLatLng] for heatmap overlays.
 */
data class CsvRecord(
    val id: String,
    val label: String,
    val category: String,
    val region: String,
    val latitude: Double,
    val longitude: Double,
    val weight: Double = 1.0,
    val attributes: Map<String, String> = emptyMap(),
) : ClusterItem {

    private val latLng = LatLng(latitude, longitude)

    override fun getPosition(): LatLng = latLng

    override fun getTitle(): String = label

    override fun getSnippet(): String = buildString {
        if (category.isNotBlank()) append(category)
        if (region.isNotBlank()) {
            if (isNotEmpty()) append(" • ")
            append(region)
        }
        if (weight != 1.0) {
            if (isNotEmpty()) append(" • ")
            val displayWeight = if (weight % 1.0 == 0.0) weight.toLong().toString() else "%.1f".format(weight)
            append("Count: $displayWeight")
        }
    }

    override fun getZIndex(): Float = 0f

    fun toWeightedLatLng(): WeightedLatLng = WeightedLatLng(latLng, weight.coerceAtLeast(0.1))
}

data class CsvColumnMapping(
    val latitudeIndex: Int?,
    val longitudeIndex: Int?,
    val idIndex: Int? = null,
    val labelIndex: Int? = null,
    val categoryIndex: Int? = null,
    val regionIndex: Int? = null,
    val weightIndex: Int? = null,
) {
    val hasCoordinates: Boolean
        get() = latitudeIndex != null && longitudeIndex != null
}

data class CsvParseResult(
    val records: List<CsvRecord>,
    val headers: List<String>,
    val mapping: CsvColumnMapping,
    val delimiter: Char,
    val skippedRows: Int,
)
