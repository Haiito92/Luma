package com.example.luma.data.local.map.route

import com.example.luma.data.local.location.LatLng

data class Route(
    val start: LatLng,
    val destination: LatLng,
    val points: List<LatLng>, // path
    val distanceMeters: Double,
    val durationSeconds: Double,
    val steps: List<RouteStep>
)

data class RouteStep(
    val distanceMeters: Double,
    val durationSeconds: Double,
    val streetName: String,
    val maneuverType: String,
    val maneuverModifier: String?,
    val location: LatLng
)