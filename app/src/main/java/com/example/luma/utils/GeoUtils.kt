package com.example.luma.utils

import com.example.luma.data.local.location.LatLng
import com.example.luma.data.local.map.route.LightingStatus
import com.example.luma.data.local.map.route.RoadLighting
import com.example.luma.data.local.map.route.RoadMatch
import com.example.luma.data.local.map.route.RoadMatchResult
import com.example.luma.data.local.map.route.Route
import com.example.luma.data.local.map.route.RouteChunk
import com.example.luma.data.local.map.route.RouteLighting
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

                val midpoint = LatLng(
                    start.latitude + (end.latitude - start.latitude) * midpointRatio,
                    start.longitude + (end.longitude - start.longitude) * midpointRatio
                )

                RouteChunk(
                    midpoint = midpoint,
                    lengthMeters = distance / chunkCount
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
    roads: List<RoadLighting>
): RoadMatchResult {
    var closestMatch: RoadMatchResult.Found? = null

    for (road in roads) {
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

