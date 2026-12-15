package com.example.luma.data.local.map.usecase

import com.example.luma.data.local.location.LatLng
import com.example.luma.data.local.map.route.LightingStatus
import com.example.luma.data.local.map.route.RoadLighting
import com.example.luma.data.local.map.route.RoadMatchResult
import com.example.luma.data.local.map.route.Route
import com.example.luma.data.local.map.route.RouteLighting
import com.example.luma.data.local.map.route.RouteLightingSegment
import com.example.luma.utils.findClosestRoad
import com.example.luma.utils.isNearAnyStreetLamp
import com.example.luma.utils.subdivideRoute

private const val ROAD_MATCH_THRESHOLD_METERS = 15.0
private const val STREET_LAMP_RADIUS_METERS = 25.0

class CalculateRouteLightingUseCase {
    fun calculateRouteLighting(
        route: Route,
        roads: List<RoadLighting>,
        streetLamps: List<LatLng> = emptyList()
    ): RouteLighting {
        var litDistance = 0.0
        var unlitDistance = 0.0
        var unknownDistance = 0.0

        val chunks = subdivideRoute(route.points)
        val segments = mutableListOf<RouteLightingSegment>()
        var currentStatus: LightingStatus? = null
        var currentPoints = mutableListOf<LatLng>()

        for (chunk in chunks) {
            val status = if (streetLamps.isNotEmpty() &&
                isNearAnyStreetLamp(chunk.midpoint, streetLamps, STREET_LAMP_RADIUS_METERS)
            ) {
                LightingStatus.LIT
            } else {
                when (
                    val match = findClosestRoad(
                        chunk.midpoint,
                        roads,
                        maxSearchDistanceMeters = ROAD_MATCH_THRESHOLD_METERS + 5.0
                    )
                ) {
                    is RoadMatchResult.Found -> {
                        if (match.distanceMeters > ROAD_MATCH_THRESHOLD_METERS) {
                            LightingStatus.UNKNOWN
                        } else {
                            match.status
                        }
                    }

                    RoadMatchResult.NotFound -> LightingStatus.UNKNOWN
                }
            }

            when (status) {
                LightingStatus.LIT -> litDistance += chunk.lengthMeters
                LightingStatus.UNLIT -> unlitDistance += chunk.lengthMeters
                LightingStatus.UNKNOWN -> unknownDistance += chunk.lengthMeters
            }

            if (status == currentStatus) {
                currentPoints.add(chunk.end)
            } else {
                if (currentStatus != null && currentPoints.size >= 2) {
                    segments.add(RouteLightingSegment(currentStatus, currentPoints))
                }
                currentStatus = status
                currentPoints = mutableListOf(chunk.start, chunk.end)
            }
        }

        if (currentStatus != null && currentPoints.size >= 2) {
            segments.add(RouteLightingSegment(currentStatus, currentPoints))
        }

        return RouteLighting(
            litDistanceMeters = litDistance,
            unlitDistanceMeters = unlitDistance,
            unknownDistanceMeters = unknownDistance,
            segments = segments
        )
    }
}
