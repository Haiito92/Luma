package com.example.luma.data.local.map.route
import com.example.luma.data.local.location.LatLng

// this is used to wrap the overpass response. The actual data used by the ui will be in route lighting
data class RoadLighting(
    val id: Long,
    val condition: LightingCondition,
    val points: List<LatLng>
)

enum class LightingCondition {
    NIGHTLY,
    ALWAYS,
    NO_LIGHTING,
    SUNSET_TO_SUNRISE,
    AUTOMATIC,
    LIMITED,
    DISUSED,
    UNKNOWN
}