package com.bwstats.parking.domain.model

import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Pure-Kotlin WGS84 geographic point so domain logic and spatial math stay
 * decoupled from Android / Google Play Services classes and run cleanly in JVM tests.
 */
data class GeoPoint(
    val latitude: Double,
    val longitude: Double,
)

enum class OccupancyTier(val label: String) {
    NO_DATA("No Data"),
    LOW("< 70%"),
    MEDIUM("70–84%"),
    HIGH("85–100%"),
    OVERLOADED("> 100%"),
}

data class ParkingGarage(
    val id: String,
    val name: String,
    val totalCapacity: Int,
    val location: GeoPoint,
)

data class StreetSegment(
    val id: String,
    val zone: String,
    val capacity22h: Int?,
    val occupancyPct22h: Double?,
    val polylines: List<List<GeoPoint>>,
    val representativePoint: GeoPoint,
) {
    val hasSurveyData: Boolean
        get() = capacity22h != null && occupancyPct22h != null

    val estimatedParked: Double
        get() = if (capacity22h != null && occupancyPct22h != null) {
            capacity22h * (occupancyPct22h / 100.0)
        } else {
            0.0
        }

    val overflowCars: Double
        get() = if (capacity22h != null && occupancyPct22h != null && occupancyPct22h > 100.0) {
            max(0.0, capacity22h * ((occupancyPct22h - 100.0) / 100.0))
        } else {
            0.0
        }

    val occupancyTier: OccupancyTier
        get() = when {
            occupancyPct22h == null -> OccupancyTier.NO_DATA
            occupancyPct22h > 100.0 -> OccupancyTier.OVERLOADED
            occupancyPct22h >= 85.0 -> OccupancyTier.HIGH
            occupancyPct22h >= 70.0 -> OccupancyTier.MEDIUM
            else -> OccupancyTier.LOW
        }

    val isSaturated: Boolean
        get() = occupancyTier == OccupancyTier.HIGH || occupancyTier == OccupancyTier.OVERLOADED
}

data class SegmentGarageMatch(
    val segment: StreetSegment,
    val nearestGarage: ParkingGarage?,
    val closestPointOnSegment: GeoPoint,
    val distanceMeters: Double,
    val withinCatchment: Boolean,
) {
    /** Estimated walking time assuming 1.25x street detour factor at 4.8 km/h (80 m/min). */
    val estimatedWalkMinutes: Int
        get() = if (distanceMeters.isFinite()) {
            ((distanceMeters * 1.25) / 80.0).roundToInt().coerceAtLeast(1)
        } else {
            0
        }

    val isUnderservedSaturated: Boolean
        get() = segment.isSaturated && !withinCatchment
}

data class GarageCatchmentSummary(
    val garage: ParkingGarage,
    val nearestSegmentsCount: Int,
    val withinCatchmentSegmentsCount: Int,
    val saturatedInCatchmentCount: Int,
    val overloadedInCatchmentCount: Int,
    val streetCapacityInCatchment: Int,
    val estimatedOverflowInCatchment: Double,
    val estimatedOverflowAllNearest: Double,
)

data class ZoneSummary(
    val zone: String,
    val totalSegments: Int,
    val surveyedSegments: Int,
    val totalStreetCapacity: Int,
    val estimatedParked: Double,
    val avgOccupancyPct: Double?,
    val saturatedCount: Int,
    val overloadedCount: Int,
    val underservedSaturatedCount: Int,
)

data class ParkingAnalyticsSnapshot(
    val catchmentRadiusMeters: Int,
    val matches: List<SegmentGarageMatch>,
    val garageSummaries: List<GarageCatchmentSummary>,
    val zoneSummaries: List<ZoneSummary>,
    val totalGarageCapacity: Int,
    val totalStreetCapacity: Int,
    val surveyedSegmentCount: Int,
    val unsurveyedSegmentCount: Int,
    val avgOccupancyPct: Double?,
    val saturatedCount: Int,
    val overloadedCount: Int,
    val underservedSaturatedCount: Int,
    val totalOverflowCars: Double,
)
