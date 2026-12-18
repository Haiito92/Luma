package com.example.luma.utils

import com.example.luma.data.local.location.LatLng
import com.example.luma.data.local.map.BoundingBox
import com.example.luma.data.local.map.route.LightingStatus
import com.example.luma.data.local.map.route.RoadLighting
import com.example.luma.data.local.map.route.RoadMatch
import com.example.luma.data.local.map.route.RoadMatchResult
import com.example.luma.data.local.map.route.Route
import com.example.luma.data.local.map.route.RouteChunk
import com.example.luma.data.local.map.route.RouteLighting
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

private const val EARTH_RADIUS_METERS = 6_371_000.0
private const val CHUNK_SIZE_METERS = 10.0

fun distanceBetween(
    pointA: LatLng,
    pointB: LatLng
): Double {
    val lat1 = Math.toRadians(pointA.latitude)
    val lat2 = Math.toRadians(pointB.latitude)

    val deltaLat = lat2 - lat1
    val deltaLon = Math.toRadians(
        pointB.longitude - pointA.longitude
    )

    val a = sin(deltaLat / 2).pow(2) +
            cos(lat1) * cos(lat2) *
            sin(deltaLon / 2).pow(2)

    val c = 2 * atan2(sqrt(a), sqrt(1 - a))

    return EARTH_RADIUS_METERS * c
}

fun subdivideRoute(
    points: List<LatLng>
): List<RouteChunk> {
    return points.zipWithNext().flatMap { (start, end) ->
        val distance = distanceBetween(start, end)

        if (distance == 0.0) {
            emptyList()
        } else {
            val chunkCount = ceil(distance / CHUNK_SIZE_METERS).toInt()

            (0 until chunkCount).map { index ->
                val startRatio = index.toDouble() / chunkCount
                val endRatio = (index + 1).toDouble() / chunkCount

                val midpointRatio = (startRatio + endRatio) / 2.0

                val chunkStart = LatLng(
                    start.latitude + (end.latitude - start.latitude) * startRatio,
                    start.longitude + (end.longitude - start.longitude) * startRatio
                )

                val chunkEnd = LatLng(
                    start.latitude + (end.latitude - start.latitude) * endRatio,
                    start.longitude + (end.longitude - start.longitude) * endRatio
                )

                val midpoint = LatLng(
                    start.latitude + (end.latitude - start.latitude) * midpointRatio,
                    start.longitude + (end.longitude - start.longitude) * midpointRatio
                )

                RouteChunk(
                    midpoint = midpoint,
                    lengthMeters = distance / chunkCount,
                    start = chunkStart,
                    end = chunkEnd
                )
            }
        }
    }
}

fun distanceToSegment(
    point: LatLng,
    segmentStart: LatLng,
    segmentEnd: LatLng
): Double {
    val referenceLatitude = Math.toRadians(point.latitude)

    fun toLocalCoordinates(coordinate: LatLng): Pair<Double, Double> {
        val x = Math.toRadians(coordinate.longitude) *
                EARTH_RADIUS_METERS * cos(referenceLatitude)

        val y = Math.toRadians(coordinate.latitude) *
                EARTH_RADIUS_METERS

        return x to y
    }

    val p = toLocalCoordinates(point)
    val a = toLocalCoordinates(segmentStart)
    val b = toLocalCoordinates(segmentEnd)

    val abX = b.first - a.first
    val abY = b.second - a.second

    val apX = p.first - a.first
    val apY = p.second - a.second

    val abLengthSquared = abX * abX + abY * abY

    if (abLengthSquared == 0.0) {
        return hypot(apX, apY)
    }

    val projection = (
            (apX * abX + apY * abY) / abLengthSquared
            ).coerceIn(0.0, 1.0)

    val closestX = a.first + projection * abX
    val closestY = a.second + projection * abY

    return hypot(p.first - closestX, p.second - closestY)
}


fun findClosestRoad(
    point: LatLng,
    roads: List<RoadLighting>,
    maxSearchDistanceMeters: Double? = null
): RoadMatchResult {
    var closestMatch: RoadMatchResult.Found? = null
    val cosLat = cos(Math.toRadians(point.latitude)).coerceAtLeast(0.1)

    for (road in roads) {
        val filterDistance = maxSearchDistanceMeters ?: closestMatch?.distanceMeters
        if (filterDistance != null) {
            val latMargin = (filterDistance + 5.0) / 111_000.0
            val lonMargin = (filterDistance + 5.0) / (111_000.0 * cosLat)
            if (point.latitude < road.minLat - latMargin ||
                point.latitude > road.maxLat + latMargin ||
                point.longitude < road.minLon - lonMargin ||
                point.longitude > road.maxLon + lonMargin
            ) {
                continue
            }
        }

        val closestDistance = road.points
            .zipWithNext()
            .minOfOrNull { (start, end) ->
                distanceToSegment(point, start, end)
            } ?: continue

        if (
            closestMatch == null ||
            closestDistance < closestMatch.distanceMeters
        ) {
            closestMatch = RoadMatchResult.Found(
                status = road.status,
                distanceMeters = closestDistance
            )
        }
    }

    return closestMatch ?: RoadMatchResult.NotFound
}

fun isNearAnyStreetLamp(
    point: LatLng,
    streetLamps: List<LatLng>,
    radiusMeters: Double = 25.0
): Boolean {
    if (streetLamps.isEmpty()) return false
    val latMargin = (radiusMeters + 5.0) / 111_000.0
    val cosLat = cos(Math.toRadians(point.latitude)).coerceAtLeast(0.1)
    val lonMargin = (radiusMeters + 5.0) / (111_000.0 * cosLat)

    for (lamp in streetLamps) {
        if (abs(lamp.latitude - point.latitude) > latMargin ||
            abs(lamp.longitude - point.longitude) > lonMargin
        ) {
            continue
        }
        if (distanceBetween(point, lamp) <= radiusMeters) {
            return true
        }
    }
    return false
}

fun isOffRoute(
    point: LatLng,
    routePoints: List<LatLng>,
    thresholdMeters: Double = 35.0
): Boolean {
    if (routePoints.size < 2) return false
    val minDistance = routePoints.zipWithNext().minOf { (start, end) ->
        distanceToSegment(point, start, end)
    }
    return minDistance > thresholdMeters
}

fun sampleRoutePoints(
    points: List<LatLng>,
    maxSamples: Int = 50,
    minStepMeters: Double = 90.0
): List<LatLng> {
    if (points.size <= 2) return points

    val sampled = mutableListOf(points.first())
    var accumulatedMeters = 0.0

    for (i in 1 until points.lastIndex) {
        accumulatedMeters += distanceBetween(points[i - 1], points[i])
        if (accumulatedMeters >= minStepMeters) {
            sampled.add(points[i])
            accumulatedMeters = 0.0
        }
    }
    sampled.add(points.last())

    if (sampled.size <= maxSamples) return sampled

    val step = (sampled.size - 1).toDouble() / (maxSamples - 1).coerceAtLeast(1)
    val indices = (0 until maxSamples - 1).map { (it * step).toInt() } + sampled.lastIndex
    return indices.distinct().map { sampled[it] }
}

fun buildCorridorBoundingBoxes(
    points: List<LatLng>,
    maxBoxes: Int = 4,
    paddingMeters: Double = 45.0
): List<BoundingBox> {
    if (points.isEmpty()) return emptyList()
    val sampled = sampleRoutePoints(points, maxSamples = 25, minStepMeters = 80.0)
    if (sampled.size == 1) {
        val point = sampled.first()
        val latPad = paddingMeters / 111_000.0
        val lonPad = paddingMeters / (111_000.0 * cos(Math.toRadians(point.latitude)).coerceAtLeast(0.1))
        return listOf(
            BoundingBox(
                south = point.latitude - latPad,
                west = point.longitude - lonPad,
                north = point.latitude + latPad,
                east = point.longitude + lonPad
            )
        )
    }

    val boxCount = maxBoxes.coerceAtLeast(1)
    val windowSize = ((sampled.size + boxCount - 1) / boxCount).coerceAtLeast(2)
    val step = (windowSize - 1).coerceAtLeast(1)

    val boxes = mutableListOf<BoundingBox>()
    var startIndex = 0
    while (startIndex < sampled.size && boxes.size < boxCount) {
        val endIndex = if (boxes.size == boxCount - 1) {
            sampled.lastIndex
        } else {
            (startIndex + windowSize - 1).coerceAtMost(sampled.lastIndex)
        }
        val window = sampled.subList(startIndex, endIndex + 1)
        val minLat = window.minOf { it.latitude }
        val maxLat = window.maxOf { it.latitude }
        val minLon = window.minOf { it.longitude }
        val maxLon = window.maxOf { it.longitude }
        val latPad = paddingMeters / 111_000.0
        val lonPad = paddingMeters / (111_000.0 * cos(Math.toRadians((minLat + maxLat) / 2.0)).coerceAtLeast(0.1))
        boxes.add(
            BoundingBox(
                south = minLat - latPad,
                west = minLon - lonPad,
                north = maxLat + latPad,
                east = maxLon + lonPad
            )
        )
        if (endIndex >= sampled.lastIndex) break
        startIndex += step
    }
    return boxes
}

fun computePerpendicularViaPoints(
    from: LatLng,
    to: LatLng
): List<LatLng> {
    val midLat = (from.latitude + to.latitude) / 2.0
    val midLon = (from.longitude + to.longitude) / 2.0
    val cosLat = cos(Math.toRadians(midLat)).coerceAtLeast(0.1)
    val dNorth = Math.toRadians(to.latitude - from.latitude) * EARTH_RADIUS_METERS
    val dEast = Math.toRadians(to.longitude - from.longitude) * EARTH_RADIUS_METERS * cosLat
    val directMeters = hypot(dEast, dNorth)
    if (directMeters < 180.0) return emptyList()

    val perpEast = -dNorth / directMeters
    val perpNorth = dEast / directMeters
    val offsetMeters = (directMeters * 0.28).coerceIn(110.0, 450.0)

    val dLat = Math.toDegrees((perpNorth * offsetMeters) / EARTH_RADIUS_METERS)
    val dLon = Math.toDegrees((perpEast * offsetMeters) / (EARTH_RADIUS_METERS * cosLat))

    return listOf(
        LatLng(midLat + dLat, midLon + dLon),
        LatLng(midLat - dLat, midLon - dLon)
    )
}

fun hasBacktrackingSpur(points: List<LatLng>): Boolean {
    val samples = sampleRoutePoints(points, maxSamples = 90, minStepMeters = 15.0)
    if (samples.size < 4) return false

    val cumDist = DoubleArray(samples.size)
    for (i in 1 until samples.size) {
        cumDist[i] = cumDist[i - 1] + distanceBetween(samples[i - 1], samples[i])
    }

    for (i in 0 until samples.size - 3) {
        var maxExcursion = 0.0
        for (j in (i + 2) until samples.size) {
            val loopLength = cumDist[j] - cumDist[i]
            if (loopLength > 260.0) break
            val stepDist = distanceBetween(samples[i], samples[j - 1])
            if (stepDist > maxExcursion) {
                maxExcursion = stepDist
            }
            if (distanceBetween(samples[i], samples[j]) < 10.0 && maxExcursion > 18.0) {
                return true
            }
        }
    }
    return false
}

fun isDistinctRoute(
    candidate: Route,
    existingRoutes: List<Route>,
    minDiffMeters: Double = 25.0,
    minDiffFraction: Double = 0.20
): Boolean {
    if (existingRoutes.isEmpty()) return true
    val samples = sampleRoutePoints(candidate.points, maxSamples = 30, minStepMeters = 25.0)
    if (samples.isEmpty()) return false

    for (existing in existingRoutes) {
        if (existing.points.size < 2) continue
        val segments = existing.points.zipWithNext()
        val diffCount = samples.count { sample ->
            segments.minOf { (a, b) -> distanceToSegment(sample, a, b) } > minDiffMeters
        }
        if (diffCount.toDouble() / samples.size < minDiffFraction) {
            return false
        }
    }
    return true
}




