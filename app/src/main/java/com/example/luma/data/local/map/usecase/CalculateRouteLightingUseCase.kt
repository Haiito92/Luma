package com.example.luma.data.local.map.usecase

import android.util.Log
import com.example.luma.data.local.map.route.LightingCondition
import com.example.luma.data.local.map.route.RoadLighting
import com.example.luma.data.local.map.route.RoadMatchResult
import com.example.luma.data.local.map.route.Route
import com.example.luma.data.local.map.route.RouteLighting
import com.example.luma.utils.findClosestRoad
import com.example.luma.utils.subdivideRoute

private const val ROAD_MATCH_THRESHOLD_METERS = 15.0

class CalculateRouteLightingUseCase {
    fun calculateRouteLighting(
        route: Route,
        roads: List<RoadLighting>
    ): RouteLighting {
        var litDistance = 0.0
        var unlitDistance = 0.0
        var unknownDistance = 0.0

        var matchedTooFar = 0
        var matchedUnknown = 0
        var matchedLit = 0
        var matchedUnlit = 0

        val chunks = subdivideRoute(route.points)

        for (chunk in chunks) {
            when (val match = findClosestRoad(chunk.midpoint, roads)) {
                is RoadMatchResult.Found -> {
                    if (match.distanceMeters > ROAD_MATCH_THRESHOLD_METERS) {
                        matchedTooFar++
                        unknownDistance += chunk.lengthMeters
                    } else {
                        when (isLightingActiveAtNight(match.condition)) {
                            true -> {
                                matchedLit++
                                litDistance += chunk.lengthMeters
                            }

                            false -> {
                                matchedUnlit++
                                unlitDistance += chunk.lengthMeters
                            }

                            null -> {
                                matchedUnknown++
                                unknownDistance += chunk.lengthMeters
                            }
                        }
                    }
                }

                RoadMatchResult.NotFound -> {
                    unknownDistance += chunk.lengthMeters
                }
            }
        }

        Log.d(
            "Routing",
            """
    Lit: $matchedLit
    Unlit: $matchedUnlit
    Unknown tag: $matchedUnknown
    Too far: $matchedTooFar
    """.trimIndent()
        )

        return RouteLighting(
            litDistanceMeters = litDistance,
            unlitDistanceMeters = unlitDistance,
            unknownDistanceMeters = unknownDistance
        )
    }
}

private fun isLightingActiveAtNight(
    condition: LightingCondition
): Boolean? {
    return when (condition) {
        LightingCondition.NIGHTLY,
        LightingCondition.ALWAYS,
        LightingCondition.SUNSET_TO_SUNRISE,
        LightingCondition.AUTOMATIC -> true

        LightingCondition.NO_LIGHTING,
        LightingCondition.LIMITED,
        LightingCondition.DISUSED -> false

        LightingCondition.UNKNOWN -> null
    }
}
