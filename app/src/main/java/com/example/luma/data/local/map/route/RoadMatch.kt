package com.example.luma.data.local.map.route

sealed interface RoadMatchResult {

    data class Found(
        val status: LightingStatus,
        val distanceMeters: Double
    ) : RoadMatchResult

    data object NotFound : RoadMatchResult
}

data class RoadMatch(
    val status: LightingStatus,
    val distanceMeters: Double
)
