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

    val lit = tags?.get("lit")?.lowercase()
    val streetLamp = tags?.get("street_lamp")?.lowercase()

    val condition = when (lit) {
        "yes" -> LightingCondition.NIGHTLY
        "24/7" -> LightingCondition.ALWAYS
        "no" -> LightingCondition.NO_LIGHTING
        "sunset-sunrise" -> LightingCondition.SUNSET_TO_SUNRISE
        "automatic" -> LightingCondition.AUTOMATIC
        "limited" -> LightingCondition.LIMITED
        "disused" -> LightingCondition.DISUSED

        else -> when (streetLamp) {
            "yes", "electric", "gas", "solar" ->
                LightingCondition.NIGHTLY

            else -> LightingCondition.UNKNOWN
        }
    }

    return RoadLighting(
        id = id,
        condition = condition,
        points = points
    )
}