package com.example.luma.data.local.map.route
import com.example.luma.data.local.location.LatLng

data class RoadLighting(
    val id: Long,
    val status: LightingStatus,
    val points: List<LatLng>
) {
    val minLat: Double = points.minOfOrNull { it.latitude } ?: 0.0
    val maxLat: Double = points.maxOfOrNull { it.latitude } ?: 0.0
    val minLon: Double = points.minOfOrNull { it.longitude } ?: 0.0
    val maxLon: Double = points.maxOfOrNull { it.longitude } ?: 0.0
}

enum class LightingStatus {
    LIT,
    UNLIT,
    UNKNOWN
}