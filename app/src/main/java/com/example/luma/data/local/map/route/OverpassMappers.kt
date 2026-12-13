package com.example.luma.data.local.map.route

import com.example.luma.data.local.location.LatLng
import com.example.luma.data.remote.overpass.OverpassElement

fun OverpassElement.toRoadLighting(): RoadLighting? {
    val points = geometry
        ?.map { coordinate ->
            LatLng(
                latitude = coordinate.lat,
                longitude = coordinate.lon
            )
        }
        ?: return null

    if (points.size < 2) return null

    val status = when (tags?.get("lit")?.lowercase()) {
        "yes" -> LightingStatus.LIT
        "no" -> LightingStatus.UNLIT
        else -> LightingStatus.UNKNOWN
    }

    return RoadLighting(
        id = id,
        status = status,
        points = points
    )
}