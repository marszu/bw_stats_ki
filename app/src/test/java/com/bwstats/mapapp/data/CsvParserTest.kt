package com.bwstats.mapapp.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CsvParserTest {

    @Test
    fun parsesStandardCommaCsvWithFlexibleHeaders() {
        val csv = """
            id,label,category,region,latitude,longitude,count
            REC-1,"Stuttgart, Mitte",Sporting,Stuttgart,48.7758,9.1829,12
            REC-2,Karlsruhe,Hunting,Karlsruhe,49.0069,8.4037,5
        """.trimIndent()

        val result = CsvParser.parse(csv)

        assertEquals(',', result.delimiter)
        assertTrue(result.mapping.hasCoordinates)
        assertEquals(2, result.records.size)
        assertEquals(0, result.skippedRows)
        assertEquals("Stuttgart, Mitte", result.records[0].label)
        assertEquals(12.0, result.records[0].weight, 0.001)
        assertEquals("Sporting", result.records[0].category)
    }

    @Test
    fun parsesSemicolonGermanCsvWithDecimalCommasAndBom() {
        val csv = "\uFEFFnr;ort;kategorie;kreis;breitengrad;laengengrad;anzahl\n" +
            "100;Freiburg;Jagd;Freiburg;47,9990;7,8421;8\n"

        val result = CsvParser.parse(csv)

        assertEquals(';', result.delimiter)
        assertEquals(1, result.records.size)
        assertEquals("Freiburg", result.records[0].label)
        assertEquals("Jagd", result.records[0].category)
        assertEquals(47.9990, result.records[0].latitude, 0.0001)
        assertEquals(7.8421, result.records[0].longitude, 0.0001)
        assertEquals(8.0, result.records[0].weight, 0.001)
    }

    @Test
    fun skipsRowsWithInvalidCoordinates() {
        val csv = """
            name,lat,lng
            Valid,48.5,9.0
            OutOfRange,95.0,9.0
            Missing,,9.0
        """.trimIndent()

        val result = CsvParser.parse(csv)

        assertEquals(1, result.records.size)
        assertEquals(2, result.skippedRows)
        assertEquals("Valid", result.records[0].label)
    }

    @Test
    fun returnsEmptyWhenCoordinateColumnsAreMissing() {
        val csv = """
            id,region,count
            1,Stuttgart,10
        """.trimIndent()

        val result = CsvParser.parse(csv)

        assertFalse(result.mapping.hasCoordinates)
        assertTrue(result.records.isEmpty())
        assertEquals(1, result.skippedRows)
    }
}
