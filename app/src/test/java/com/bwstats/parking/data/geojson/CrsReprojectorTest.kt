package com.bwstats.parking.data.geojson

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CrsReprojectorTest {

    @Test
    fun reprojectsCannstatterCarreWebMercatorToBadCannstattWgs84() {
        // Coordinates from Parkbauten.geojson feature #1 (Cannstatter Carré)
        val x = 1026545.2804460613
        val y = 6241241.096433666

        assertTrue(CrsReprojector.isWebMercator("urn:ogc:def:crs:EPSG::3857", x, y))
        val point = CrsReprojector.toWgs84(x, y, "urn:ogc:def:crs:EPSG::3857")

        assertEquals(48.801465, point.latitude, 0.0005)
        assertEquals(9.221613, point.longitude, 0.0005)
    }

    @Test
    fun leavesWgs84CoordinatesUnchanged() {
        assertFalse(CrsReprojector.isWebMercator("urn:ogc:def:crs:OGC:1.3:CRS84", 9.2216, 48.8015))
        val point = CrsReprojector.toWgs84(9.2216, 48.8015, "urn:ogc:def:crs:OGC:1.3:CRS84")

        assertEquals(48.8015, point.latitude, 1e-6)
        assertEquals(9.2216, point.longitude, 1e-6)
    }

    @Test
    fun detectsWebMercatorEvenWithoutDeclaredCrsHeader() {
        assertTrue(CrsReprojector.isWebMercator(null, 1026545.0, 6241241.0))
    }
}
