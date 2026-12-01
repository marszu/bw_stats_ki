package com.bwstats.parking.data.geojson

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class GeoJsonParserTest {

    @Test
    fun parsesBundledParkbautenGeoJsonAndReprojectsToBadCannstatt() {
        val file = File("src/main/assets/Parkbauten.geojson")
        assertTrue("Expected Parkbauten.geojson asset", file.exists())

        val result = file.inputStream().use { GeoJsonParser.parse(it) }

        assertTrue(result.reprojectedFromWebMercator)
        assertEquals(6, result.garages.size)
        assertEquals(0, result.segments.size)
        assertEquals(1549, result.garages.sumOf { it.totalCapacity })

        result.garages.forEach { garage ->
            assertTrue(
                "Garage ${garage.name} lat out of Bad Cannstatt bounds: ${garage.location.latitude}",
                garage.location.latitude in 48.79..48.82,
            )
            assertTrue(
                "Garage ${garage.name} lng out of Bad Cannstatt bounds: ${garage.location.longitude}",
                garage.location.longitude in 9.20..9.25,
            )
        }
    }

    @Test
    fun parsesBundledStreckenabschnitteGeoJsonWithNullAndPercentValues() {
        val file = File("src/main/assets/Streckenabschnitte_BadCannstatt_Daten.geojson")
        assertTrue("Expected Streckenabschnitte_BadCannstatt_Daten.geojson asset", file.exists())

        val result = file.inputStream().use { GeoJsonParser.parse(it) }

        assertFalse(result.reprojectedFromWebMercator)
        assertEquals(762, result.segments.size)
        assertEquals(422, result.segments.count { it.hasSurveyData })
        assertEquals(340, result.segments.count { !it.hasSurveyData })
        assertEquals(4189, result.segments.sumOf { it.capacity22h ?: 0 })
        assertEquals(setOf("Ca1", "Ca2", "Ca3", "Ca4", "Ca5", "Ca6", "Ca7", "Ca8"), result.segments.map { it.zone }.toSet())
    }
}
