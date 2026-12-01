package com.bwstats.parking.data.geojson

import com.bwstats.parking.domain.model.GeoPoint
import com.bwstats.parking.domain.model.ParkingGarage
import com.bwstats.parking.domain.model.StreetSegment
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.InputStream
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets

data class GeoJsonParseResult(
    val garages: List<ParkingGarage>,
    val segments: List<StreetSegment>,
    val declaredCrs: String?,
    val reprojectedFromWebMercator: Boolean,
    val skippedFeatures: Int,
)

/**
 * Parses GeoJSON FeatureCollections containing either Point features (parking garages)
 * or LineString / MultiLineString features (street parking segments), automatically
 * reprojecting EPSG:3857 geometries to WGS84 and handling German number/percentage strings.
 */
object GeoJsonParser {

    fun parse(inputStream: InputStream): GeoJsonParseResult {
        val text = InputStreamReader(inputStream, StandardCharsets.UTF_8).use { it.readText() }
        return parse(text)
    }

    fun parse(rawJson: String): GeoJsonParseResult {
        val clean = rawJson.removePrefix("\uFEFF")
        val root = JsonParser.parseString(clean).asJsonObject
        val declaredCrs = root.getAsJsonObject("crs")
            ?.getAsJsonObject("properties")
            ?.get("name")
            ?.takeIf { !it.isJsonNull }
            ?.asString

        val features = root.getAsJsonArray("features") ?: JsonArray()
        val garages = mutableListOf<ParkingGarage>()
        val segments = mutableListOf<StreetSegment>()
        var reprojected = false
        var skipped = 0

        for (index in 0 until features.size()) {
            val feature = features[index].takeIf { it.isJsonObject }?.asJsonObject
            if (feature == null) {
                skipped++
                continue
            }
            val geometry = feature.get("geometry")?.takeIf { it.isJsonObject }?.asJsonObject
            val properties = feature.get("properties")?.takeIf { it.isJsonObject }?.asJsonObject ?: JsonObject()
            if (geometry == null) {
                skipped++
                continue
            }

            val geomType = geometry.get("type")?.takeIf { !it.isJsonNull }?.asString ?: ""
            val coords = geometry.get("coordinates")
            if (coords == null || !coords.isJsonArray) {
                skipped++
                continue
            }

            when (geomType) {
                "Point" -> {
                    val pair = parseCoordinatePair(coords.asJsonArray)
                    if (pair == null) {
                        skipped++
                        continue
                    }
                    if (CrsReprojector.isWebMercator(declaredCrs, pair.first, pair.second)) {
                        reprojected = true
                    }
                    val location = CrsReprojector.toWgs84(pair.first, pair.second, declaredCrs)
                    val id = readString(properties, "id", "ID") ?: "GARAGE-${index + 1}"
                    val name = readString(properties, "Name", "name", "Bezeichnung", "title") ?: "Garage $id"
                    val capacity = readInt(
                        properties,
                        "Parkplatzkapazität (Gesamt)",
                        "Parkplatzkapazitaet (Gesamt)",
                        "capacity",
                        "total_capacity",
                        "kapazitaet",
                    ) ?: 0
                    garages.add(
                        ParkingGarage(
                            id = id,
                            name = name,
                            totalCapacity = capacity,
                            location = location,
                        )
                    )
                }

                "LineString", "MultiLineString" -> {
                    val rawLines = if (geomType == "LineString") {
                        listOf(coords.asJsonArray)
                    } else {
                        coords.asJsonArray.mapNotNull { it.takeIf { el -> el.isJsonArray }?.asJsonArray }
                    }

                    val polylines = rawLines.mapNotNull { lineArray ->
                        val points = lineArray.mapNotNull { ptEl ->
                            val ptArr = ptEl.takeIf { it.isJsonArray }?.asJsonArray ?: return@mapNotNull null
                            val pair = parseCoordinatePair(ptArr) ?: return@mapNotNull null
                            if (CrsReprojector.isWebMercator(declaredCrs, pair.first, pair.second)) {
                                reprojected = true
                            }
                            CrsReprojector.toWgs84(pair.first, pair.second, declaredCrs)
                        }
                        points.takeIf { it.size >= 2 }
                    }

                    if (polylines.isEmpty()) {
                        skipped++
                        continue
                    }

                    val allPoints = polylines.flatten()
                    val representative = GeoPoint(
                        latitude = allPoints.map { it.latitude }.average(),
                        longitude = allPoints.map { it.longitude }.average(),
                    )

                    val id = readString(properties, "ID", "id") ?: "SEG-${index + 1}"
                    val zone = readString(
                        properties,
                        "Parkraummanagement-Teilgebiete",
                        "zone",
                        "Teilgebiet",
                        "district",
                    ) ?: "Unknown"
                    val capacity = readInt(
                        properties,
                        "Parkplatzkapazität (22Uhr)",
                        "Parkplatzkapazitaet (22Uhr)",
                        "capacity_22h",
                        "capacity",
                    )
                    val occupancyPct = readPercent(
                        properties,
                        "Parkplatzauslastung (22Uhr)",
                        "occupancy_22h",
                        "occupancy",
                        "auslastung",
                    )

                    segments.add(
                        StreetSegment(
                            id = id,
                            zone = zone,
                            capacity22h = capacity,
                            occupancyPct22h = occupancyPct,
                            polylines = polylines,
                            representativePoint = representative,
                        )
                    )
                }

                else -> skipped++
            }
        }

        return GeoJsonParseResult(
            garages = garages,
            segments = segments,
            declaredCrs = declaredCrs,
            reprojectedFromWebMercator = reprojected,
            skippedFeatures = skipped,
        )
    }

    private fun parseCoordinatePair(array: JsonArray): Pair<Double, Double>? {
        if (array.size() < 2) return null
        val x = array[0].asDoubleOrNull() ?: return null
        val y = array[1].asDoubleOrNull() ?: return null
        return x to y
    }

    private fun readString(props: JsonObject, vararg keys: String): String? {
        for (key in keys) {
            val el = props.get(key)
            if (el != null && !el.isJsonNull) {
                val str = el.asString.trim()
                if (str.isNotEmpty()) return str
            }
        }
        return null
    }

    private fun readInt(props: JsonObject, vararg keys: String): Int? {
        val raw = readString(props, *keys) ?: return null
        val normalized = raw.replace(" ", "").replace(",", ".")
        return normalized.toDoubleOrNull()?.toInt()
    }

    private fun readPercent(props: JsonObject, vararg keys: String): Double? {
        val raw = readString(props, *keys) ?: return null
        val normalized = raw.replace("%", "").replace(" ", "").replace(",", ".")
        return normalized.toDoubleOrNull()
    }

    private fun JsonElement.asDoubleOrNull(): Double? {
        if (isJsonNull || !isJsonPrimitive) return null
        return runCatching { asDouble }.getOrNull()
    }
}
