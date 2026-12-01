package com.bwstats.parking.data.geojson

import com.bwstats.parking.domain.model.GeoPoint
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.exp

/**
 * Reprojects Web Mercator (EPSG:3857) coordinates into WGS84 (EPSG:4326) latitude/longitude.
 * Necessary because Parkbauten.geojson uses EPSG:3857 while Google Maps and
 * Streckenabschnitte_BadCannstatt_Daten.geojson use WGS84/CRS84.
 */
object CrsReprojector {

    private const val EARTH_RADIUS_METERS = 6378137.0

    fun isWebMercator(declaredCrsName: String?, x: Double, y: Double): Boolean {
        if (declaredCrsName != null && (declaredCrsName.contains("3857") || declaredCrsName.contains("900913"))) {
            return true
        }
        return abs(x) > 180.0 || abs(y) > 90.0
    }

    fun webMercatorToWgs84(x: Double, y: Double): GeoPoint {
        val longitude = Math.toDegrees(x / EARTH_RADIUS_METERS)
        val latitude = Math.toDegrees(2.0 * atan(exp(y / EARTH_RADIUS_METERS)) - PI / 2.0)
        return GeoPoint(latitude = latitude, longitude = longitude)
    }

    fun toWgs84(x: Double, y: Double, declaredCrsName: String? = null): GeoPoint {
        return if (isWebMercator(declaredCrsName, x, y)) {
            webMercatorToWgs84(x, y)
        } else {
            // GeoJSON coordinates are [longitude, latitude]
            GeoPoint(latitude = y, longitude = x)
        }
    }
}
