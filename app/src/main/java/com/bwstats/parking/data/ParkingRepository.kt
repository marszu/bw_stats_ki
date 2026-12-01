package com.bwstats.parking.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.bwstats.parking.data.geojson.GeoJsonParseResult
import com.bwstats.parking.data.geojson.GeoJsonParser
import com.bwstats.parking.domain.model.ParkingGarage
import com.bwstats.parking.domain.model.StreetSegment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class LoadedParkingDatasets(
    val garages: List<ParkingGarage>,
    val segments: List<StreetSegment>,
    val garageSourceLabel: String,
    val segmentSourceLabel: String,
)

class ParkingRepository(private val context: Context) {

    suspend fun loadBundledBadCannstatt(): LoadedParkingDatasets = withContext(Dispatchers.IO) {
        val garageResult = context.assets.open(DEFAULT_GARAGES_ASSET).use { GeoJsonParser.parse(it) }
        val segmentResult = context.assets.open(DEFAULT_SEGMENTS_ASSET).use { GeoJsonParser.parse(it) }
        LoadedParkingDatasets(
            garages = garageResult.garages,
            segments = segmentResult.segments,
            garageSourceLabel = DEFAULT_GARAGES_ASSET,
            segmentSourceLabel = DEFAULT_SEGMENTS_ASSET,
        )
    }

    suspend fun importGeoJson(uri: Uri): Pair<String, GeoJsonParseResult> = withContext(Dispatchers.IO) {
        val name = resolveDisplayName(uri) ?: uri.lastPathSegment ?: "imported.geojson"
        val result = context.contentResolver.openInputStream(uri)?.use { stream ->
            GeoJsonParser.parse(stream)
        } ?: error("Could not open selected GeoJSON file")
        name to result
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }

    companion object {
        const val DEFAULT_GARAGES_ASSET = "Parkbauten.geojson"
        const val DEFAULT_SEGMENTS_ASSET = "Streckenabschnitte_BadCannstatt_Daten.geojson"
    }
}
