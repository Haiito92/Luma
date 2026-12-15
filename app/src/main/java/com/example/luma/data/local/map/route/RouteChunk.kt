package com.example.luma.data.local.map.route

import com.example.luma.data.local.location.LatLng

data class RouteChunk(
    val midpoint: LatLng,
    val lengthMeters: Double,
    val start: LatLng = midpoint,
    val end: LatLng = midpoint
)
