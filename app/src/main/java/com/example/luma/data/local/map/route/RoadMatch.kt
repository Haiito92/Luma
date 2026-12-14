package com.example.luma.data.local.map.route

sealed interface RoadMatchResult {

    data class Found(
        val condition: LightingCondition,
        val distanceMeters: Double
    ) : RoadMatchResult

    data object NotFound : RoadMatchResult
}

data class RoadMatch(
    val condition: LightingCondition,
    val distanceMeters: Double
)
