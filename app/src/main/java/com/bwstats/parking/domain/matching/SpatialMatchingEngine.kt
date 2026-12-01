package com.bwstats.parking.domain.matching

import com.bwstats.parking.domain.model.GarageCatchmentSummary
import com.bwstats.parking.domain.model.GeoPoint
import com.bwstats.parking.domain.model.OccupancyTier
import com.bwstats.parking.domain.model.ParkingAnalyticsSnapshot
import com.bwstats.parking.domain.model.ParkingGarage
import com.bwstats.parking.domain.model.SegmentGarageMatch
import com.bwstats.parking.domain.model.StreetSegment
import com.bwstats.parking.domain.model.ZoneSummary
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Matches on-street parking segments against off-street parking garages using
 * exact point-to-polyline geodesic distance, computes walking catchment coverage,
 * detects underserved high-demand hotspots, and aggregates zone/garage KPIs.
 */
object SpatialMatchingEngine {

    private const val EARTH_RADIUS_METERS = 6371000.0

    fun haversineMeters(a: GeoPoint, b: GeoPoint): Double {
        val lat1 = Math.toRadians(a.latitude)
        val lat2 = Math.toRadians(b.latitude)
        val dLat = Math.toRadians(b.latitude - a.latitude)
        val dLon = Math.toRadians(b.longitude - a.longitude)
        val sinLat = sin(dLat / 2.0)
        val sinLon = sin(dLon / 2.0)
        val h = sinLat * sinLat + cos(lat1) * cos(lat2) * sinLon * sinLon
        return 2.0 * EARTH_RADIUS_METERS * asin(sqrt(h.coerceIn(0.0, 1.0)))
    }

    /**
     * Finds the closest point on a [MultiLineString]-style polyline collection to [target]
     * and returns that point together with its Haversine distance in meters.
     */
    fun closestPointOnPolylines(
        target: GeoPoint,
        polylines: List<List<GeoPoint>>,
    ): Pair<GeoPoint, Double> {
        var bestPoint: GeoPoint? = null
        var bestDistance = Double.POSITIVE_INFINITY

        val cosLat = cos(Math.toRadians(target.latitude)).coerceAtLeast(1e-6)

        for (line in polylines) {
            if (line.size == 1) {
                val p = line[0]
                val d = haversineMeters(target, p)
                if (d < bestDistance) {
                    bestDistance = d
                    bestPoint = p
                }
                continue
            }
            for (i in 0 until line.size - 1) {
                val a = line[i]
                val b = line[i + 1]
                val candidate = projectPointOntoSegment(target, a, b, cosLat)
                val d = haversineMeters(target, candidate)
                if (d < bestDistance) {
                    bestDistance = d
                    bestPoint = candidate
                }
            }
        }

        return (bestPoint ?: target) to bestDistance
    }

    private fun projectPointOntoSegment(
        p: GeoPoint,
        a: GeoPoint,
        b: GeoPoint,
        cosLat: Double,
    ): GeoPoint {
        val ax = a.longitude * cosLat
        val ay = a.latitude
        val bx = b.longitude * cosLat
        val by = b.latitude
        val px = p.longitude * cosLat
        val py = p.latitude

        val abx = bx - ax
        val aby = by - ay
        val abLenSq = abx * abx + aby * aby
        if (abLenSq <= 1e-18) return a

        val t = (((px - ax) * abx + (py - ay) * aby) / abLenSq).coerceIn(0.0, 1.0)
        return GeoPoint(
            latitude = a.latitude + t * (b.latitude - a.latitude),
            longitude = a.longitude + t * (b.longitude - a.longitude),
        )
    }

    fun analyze(
        garages: List<ParkingGarage>,
        segments: List<StreetSegment>,
        catchmentRadiusMeters: Int,
    ): ParkingAnalyticsSnapshot {
        val radius = catchmentRadiusMeters.toDouble()

        val matches = segments.map { segment ->
            if (garages.isEmpty()) {
                SegmentGarageMatch(
                    segment = segment,
                    nearestGarage = null,
                    closestPointOnSegment = segment.representativePoint,
                    distanceMeters = Double.POSITIVE_INFINITY,
                    withinCatchment = false,
                )
            } else {
                var nearest: ParkingGarage = garages.first()
                var bestPoint = segment.representativePoint
                var bestDist = Double.POSITIVE_INFINITY

                for (garage in garages) {
                    val (pt, dist) = closestPointOnPolylines(garage.location, segment.polylines)
                    if (dist < bestDist) {
                        bestDist = dist
                        bestPoint = pt
                        nearest = garage
                    }
                }

                SegmentGarageMatch(
                    segment = segment,
                    nearestGarage = nearest,
                    closestPointOnSegment = bestPoint,
                    distanceMeters = bestDist,
                    withinCatchment = bestDist <= radius,
                )
            }
        }

        val garageSummaries = garages.map { garage ->
            val nearestMatches = matches.filter { it.nearestGarage?.id == garage.id }
            val inCatchment = nearestMatches.filter { it.withinCatchment }
            val surveyedInCatchment = inCatchment.filter { it.segment.hasSurveyData }
            GarageCatchmentSummary(
                garage = garage,
                nearestSegmentsCount = nearestMatches.size,
                withinCatchmentSegmentsCount = inCatchment.size,
                saturatedInCatchmentCount = surveyedInCatchment.count { it.segment.isSaturated },
                overloadedInCatchmentCount = surveyedInCatchment.count {
                    it.segment.occupancyTier == OccupancyTier.OVERLOADED
                },
                streetCapacityInCatchment = surveyedInCatchment.sumOf { it.segment.capacity22h ?: 0 },
                estimatedOverflowInCatchment = surveyedInCatchment.sumOf { it.segment.overflowCars },
                estimatedOverflowAllNearest = nearestMatches.sumOf { it.segment.overflowCars },
            )
        }.sortedByDescending { it.saturatedInCatchmentCount }

        val zoneSummaries = matches
            .groupBy { it.segment.zone }
            .entries
            .sortedBy { it.key }
            .map { (zone, zoneMatches) ->
                val surveyed = zoneMatches.filter { it.segment.hasSurveyData }
                val totalCap = surveyed.sumOf { it.segment.capacity22h ?: 0 }
                val totalParked = surveyed.sumOf { it.segment.estimatedParked }
                ZoneSummary(
                    zone = zone,
                    totalSegments = zoneMatches.size,
                    surveyedSegments = surveyed.size,
                    totalStreetCapacity = totalCap,
                    estimatedParked = totalParked,
                    avgOccupancyPct = if (totalCap > 0) (totalParked / totalCap) * 100.0 else null,
                    saturatedCount = surveyed.count { it.segment.isSaturated },
                    overloadedCount = surveyed.count { it.segment.occupancyTier == OccupancyTier.OVERLOADED },
                    underservedSaturatedCount = surveyed.count { it.isUnderservedSaturated },
                )
            }

        val surveyedMatches = matches.filter { it.segment.hasSurveyData }
        val totalStreetCap = surveyedMatches.sumOf { it.segment.capacity22h ?: 0 }
        val totalParked = surveyedMatches.sumOf { it.segment.estimatedParked }

        return ParkingAnalyticsSnapshot(
            catchmentRadiusMeters = catchmentRadiusMeters,
            matches = matches,
            garageSummaries = garageSummaries,
            zoneSummaries = zoneSummaries,
            totalGarageCapacity = garages.sumOf { it.totalCapacity },
            totalStreetCapacity = totalStreetCap,
            surveyedSegmentCount = surveyedMatches.size,
            unsurveyedSegmentCount = matches.size - surveyedMatches.size,
            avgOccupancyPct = if (totalStreetCap > 0) (totalParked / totalStreetCap) * 100.0 else null,
            saturatedCount = surveyedMatches.count { it.segment.isSaturated },
            overloadedCount = surveyedMatches.count { it.segment.occupancyTier == OccupancyTier.OVERLOADED },
            underservedSaturatedCount = surveyedMatches.count { it.isUnderservedSaturated },
            totalOverflowCars = surveyedMatches.sumOf { it.segment.overflowCars },
        )
    }
}
