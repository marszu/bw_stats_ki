package com.bwstats.mapapp.data

import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets

/**
 * RFC-4180 CSV parser with automatic delimiter detection (comma, semicolon, tab),
 * UTF-8 BOM stripping, and flexible column auto-detection so various registry CSV schemas
 * can be plotted without hardcoding a single header layout.
 */
object CsvParser {

    private val latAliases = setOf("lat", "latitude", "y", "breitengrad", "geo_lat")
    private val lngAliases = setOf("lng", "lon", "long", "longitude", "x", "laengengrad", "geo_lng", "geo_lon")
    private val idAliases = setOf("id", "record_id", "reg_id", "registry_id", "nr", "nummer")
    private val labelAliases = setOf("label", "title", "name", "location", "ort", "standort", "bezeichnung")
    private val categoryAliases = setOf("category", "type", "permit_type", "license_type", "kategorie", "typ", "art")
    private val regionAliases = setOf("region", "district", "city", "municipality", "county", "stadt", "kreis", "landkreis", "gemeinde", "plz", "postal_code", "zip")
    private val weightAliases = setOf("weight", "count", "quantity", "total", "registered_count", "anzahl", "wert", "value")

    fun parse(inputStream: InputStream): CsvParseResult {
        val text = BufferedReader(InputStreamReader(inputStream, StandardCharsets.UTF_8)).use { it.readText() }
        return parse(text)
    }

    fun parse(rawText: String): CsvParseResult {
        val cleanText = rawText.removePrefix("\uFEFF")
        val firstNonEmptyLine = cleanText.lineSequence().firstOrNull { it.isNotBlank() }
            ?: return CsvParseResult(
                records = emptyList(),
                headers = emptyList(),
                mapping = CsvColumnMapping(null, null),
                delimiter = ',',
                skippedRows = 0,
            )

        val delimiter = detectDelimiter(firstNonEmptyLine)
        val rows = parseRows(cleanText, delimiter).filter { row -> row.any { it.isNotBlank() } }
        if (rows.isEmpty()) {
            return CsvParseResult(
                records = emptyList(),
                headers = emptyList(),
                mapping = CsvColumnMapping(null, null),
                delimiter = delimiter,
                skippedRows = 0,
            )
        }

        val headers = rows.first().map { it.trim() }
        val mapping = detectMapping(headers)
        if (!mapping.hasCoordinates) {
            return CsvParseResult(
                records = emptyList(),
                headers = headers,
                mapping = mapping,
                delimiter = delimiter,
                skippedRows = (rows.size - 1).coerceAtLeast(0),
            )
        }

        val records = mutableListOf<CsvRecord>()
        var skippedRows = 0
        val allowDecimalComma = delimiter == ';' || delimiter == '\t'

        for (rowIndex in 1 until rows.size) {
            val row = rows[rowIndex]
            val lat = row.getOrNull(mapping.latitudeIndex!!)?.let { parseDouble(it, allowDecimalComma) }
            val lng = row.getOrNull(mapping.longitudeIndex!!)?.let { parseDouble(it, allowDecimalComma) }

            if (lat == null || lng == null || lat !in -90.0..90.0 || lng !in -180.0..180.0) {
                skippedRows++
                continue
            }

            val id = mapping.idIndex?.let { row.getOrNull(it)?.trim() }?.takeIf { it.isNotEmpty() }
                ?: "ROW-$rowIndex"
            val label = mapping.labelIndex?.let { row.getOrNull(it)?.trim() }?.takeIf { it.isNotEmpty() }
                ?: id
            val category = mapping.categoryIndex?.let { row.getOrNull(it)?.trim() }.orEmpty()
                .ifBlank { "Uncategorized" }
            val region = mapping.regionIndex?.let { row.getOrNull(it)?.trim() }.orEmpty()
            val weight = mapping.weightIndex
                ?.let { row.getOrNull(it) }
                ?.let { parseDouble(it, allowDecimalComma) }
                ?.takeIf { it > 0.0 }
                ?: 1.0

            val attributes = buildMap {
                headers.forEachIndexed { colIndex, header ->
                    val value = row.getOrNull(colIndex)?.trim().orEmpty()
                    if (header.isNotBlank() && value.isNotEmpty()) {
                        put(header, value)
                    }
                }
            }

            records.add(
                CsvRecord(
                    id = id,
                    label = label,
                    category = category,
                    region = region,
                    latitude = lat,
                    longitude = lng,
                    weight = weight,
                    attributes = attributes,
                )
            )
        }

        return CsvParseResult(
            records = records,
            headers = headers,
            mapping = mapping,
            delimiter = delimiter,
            skippedRows = skippedRows,
        )
    }

    internal fun detectDelimiter(headerLine: String): Char {
        val candidates = listOf(',', ';', '\t')
        return candidates.maxByOrNull { candidate -> countOutsideQuotes(headerLine, candidate) } ?: ','
    }

    internal fun detectMapping(headers: List<String>): CsvColumnMapping {
        val normalized = headers.map { normalizeHeader(it) }
        return CsvColumnMapping(
            latitudeIndex = findFirstMatch(normalized, latAliases),
            longitudeIndex = findFirstMatch(normalized, lngAliases),
            idIndex = findFirstMatch(normalized, idAliases),
            labelIndex = findFirstMatch(normalized, labelAliases),
            categoryIndex = findFirstMatch(normalized, categoryAliases),
            regionIndex = findFirstMatch(normalized, regionAliases),
            weightIndex = findFirstMatch(normalized, weightAliases),
        )
    }

    private fun normalizeHeader(raw: String): String =
        raw.trim().lowercase().replace(Regex("[\\s\\-]+"), "_")

    private fun findFirstMatch(normalizedHeaders: List<String>, aliases: Set<String>): Int? {
        val exact = normalizedHeaders.indexOfFirst { it in aliases }
        if (exact >= 0) return exact
        return normalizedHeaders.indexOfFirst { header -> aliases.any { alias -> header.endsWith("_$alias") } }
            .takeIf { it >= 0 }
    }

    private fun parseDouble(raw: String, allowDecimalComma: Boolean): Double? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val normalized = if (allowDecimalComma && ',' in trimmed && '.' !in trimmed) {
            trimmed.replace(',', '.')
        } else {
            trimmed
        }
        return normalized.toDoubleOrNull()
    }

    private fun countOutsideQuotes(line: String, target: Char): Int {
        var inQuotes = false
        var count = 0
        for (ch in line) {
            when (ch) {
                '"' -> inQuotes = !inQuotes
                target -> if (!inQuotes) count++
            }
        }
        return count
    }

    private fun parseRows(content: String, delimiter: Char): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0

        while (i < content.length) {
            val ch = content[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < content.length && content[i + 1] == '"') {
                        field.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    field.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> inQuotes = true
                    delimiter -> {
                        currentRow.add(field.toString())
                        field.clear()
                    }
                    '\r' -> {
                        if (i + 1 < content.length && content[i + 1] == '\n') {
                            i++
                        }
                        currentRow.add(field.toString())
                        field.clear()
                        rows.add(currentRow)
                        currentRow = mutableListOf()
                    }
                    '\n' -> {
                        currentRow.add(field.toString())
                        field.clear()
                        rows.add(currentRow)
                        currentRow = mutableListOf()
                    }
                    else -> field.append(ch)
                }
            }
            i++
        }

        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(field.toString())
            rows.add(currentRow)
        }

        return rows
    }
}
