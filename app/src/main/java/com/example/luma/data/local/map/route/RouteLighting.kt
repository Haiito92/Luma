package com.example.luma.data.local.map.route

import com.example.luma.data.local.location.LatLng

data class RouteLightingSegment(
    val status: LightingStatus,
    val points: List<LatLng>
)

data class RouteLighting(
    val litDistanceMeters: Double,
    val unlitDistanceMeters: Double,
    val unknownDistanceMeters: Double,
    val segments: List<RouteLightingSegment> = emptyList()
) {
    val totalDistanceMeters: Double
        get() = litDistanceMeters + unlitDistanceMeters + unknownDistanceMeters

    val litPercentage: Double
        get() = percentage(litDistanceMeters)

    val unlitPercentage: Double
        get() = percentage(unlitDistanceMeters)

    val unknownPercentage: Double
        get() = percentage(unknownDistanceMeters)

    private fun percentage(distance: Double): Double {
        return if (totalDistanceMeters > 0.0) {
            distance / totalDistanceMeters * 100.0
        } else {
            0.0
        }
    }
}