package com.bwstats.parking.domain.matching

import com.bwstats.parking.data.geojson.GeoJsonParser
import com.bwstats.parking.domain.model.GeoPoint
import com.bwstats.parking.domain.model.ParkingGarage
import com.bwstats.parking.domain.model.StreetSegment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SpatialMatchingEngineTest {

    @Test
    fun projectsPointOntoMidpointOfStraightPolyline() {
        val line = listOf(
            listOf(
                GeoPoint(48.8000, 9.2100),
                GeoPoint(48.8000, 9.2200),
            )
        )
        val garage = GeoPoint(48.8010, 9.2150)

        val (closest, distanceMeters) = SpatialMatchingEngine.closestPointOnPolylines(garage, line)

        assertEquals(48.8000, closest.latitude, 1e-5)
        assertEquals(9.2150, closest.longitude, 1e-5)
        // 0.001 degrees latitude is ~111.2m
        assertEquals(111.2, distanceMeters, 3.0)
    }

    @Test
    fun flagsUnderservedSaturatedSegmentsOutsideCatchmentRadius() {
        val garage = ParkingGarage("1", "Test Garage", 200, GeoPoint(48.8000, 9.2100))
        val nearOverloaded = StreetSegment(
            id = "NEAR",
            zone = "Ca1",
            capacity22h = 20,
            occupancyPct22h = 115.0,
            polylines = listOf(listOf(GeoPoint(48.8010, 9.2100), GeoPoint(48.8015, 9.2100))),
            representativePoint = GeoPoint(48.80125, 9.2100),
        )
        val farSaturated = StreetSegment(
            id = "FAR",
            zone = "Ca2",
            capacity22h = 15,
            occupancyPct22h = 95.0,
            polylines = listOf(listOf(GeoPoint(48.8060, 9.2100), GeoPoint(48.8065, 9.2100))),
            representativePoint = GeoPoint(48.80625, 9.2100),
        )

        val snapshot = SpatialMatchingEngine.analyze(listOf(garage), listOf(nearOverloaded, farSaturated), 300)

        val nearMatch = snapshot.matches.first { it.segment.id == "NEAR" }
        val farMatch = snapshot.matches.first { it.segment.id == "FAR" }

        assertTrue(nearMatch.withinCatchment)
        assertFalse(nearMatch.isUnderservedSaturated)
        assertFalse(farMatch.withinCatchment)
        assertTrue(farMatch.isUnderservedSaturated)
        assertEquals(1, snapshot.underservedSaturatedCount)
        assertEquals(3.0, snapshot.totalOverflowCars, 0.01)
    }

    @Test
    fun matchesRealBadCannstattDatasetsCleanly() {
        val garages = File("src/main/assets/Parkbauten.geojson").inputStream().use { GeoJsonParser.parse(it).garages }
        val segments = File("src/main/assets/Streckenabschnitte_BadCannstatt_Daten.geojson").inputStream().use { GeoJsonParser.parse(it).segments }

        val snapshot300 = SpatialMatchingEngine.analyze(garages, segments, 300)
        val snapshot500 = SpatialMatchingEngine.analyze(garages, segments, 500)

        assertEquals(1549, snapshot300.totalGarageCapacity)
        assertEquals(4189, snapshot300.totalStreetCapacity)
        assertEquals(422, snapshot300.surveyedSegmentCount)
        assertEquals(340, snapshot300.unsurveyedSegmentCount)
        assertEquals(243, snapshot300.saturatedCount)
        assertEquals(22, snapshot300.overloadedCount)
        assertEquals(8, snapshot300.zoneSummaries.size)
        assertEquals(6, snapshot300.garageSummaries.size)
        assertTrue(snapshot300.matches.all { it.nearestGarage != null && it.distanceMeters < 1500.0 })
        assertTrue(
            snapshot300.matches
                .filter { it.segment.hasSurveyData }
                .all { it.distanceMeters < 1000.0 }
        )

        // Expanding catchment from 300m to 500m must reduce or keep equal underserved saturated count
        assertTrue(snapshot500.underservedSaturatedCount < snapshot300.underservedSaturatedCount)
        val ca1 = snapshot300.zoneSummaries.first { it.zone == "Ca1" }
        assertNotNull(ca1.avgOccupancyPct)
        assertEquals(91.4, ca1.avgOccupancyPct!!, 0.5)
    }
}
