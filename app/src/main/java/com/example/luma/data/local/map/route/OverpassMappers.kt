package com.example.luma.data.local.map.route

import com.example.luma.data.local.location.LatLng
import com.example.luma.data.remote.overpass.OverpassElement

private val LIT_VALUES = setOf("yes", "24/7", "sunset-sunrise", "dusk-dawn", "automatic")
private val UNLIT_VALUES = setOf("no", "disused")
private val INACTIVE_LAMP_OPERATIONAL_STATUSES = setOf("broken", "closed", "non_operational")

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
        in LIT_VALUES -> LightingStatus.LIT
        in UNLIT_VALUES -> LightingStatus.UNLIT
        else -> LightingStatus.UNKNOWN
    }

    return RoadLighting(
        id = id,
        status = status,
        points = points
    )
}

fun OverpassElement.toStreetLampLocation(): LatLng? {
    if (type != "node") return null
    val latitude = lat ?: return null
    val longitude = lon ?: return null

    val elementTags = tags ?: return null
    val isLamp = elementTags["highway"] == "street_lamp" || elementTags["man_made"] == "street_lamp"
    if (!isLamp) return null

    if (elementTags["disused"]?.lowercase() == "yes") return null
    if (elementTags["abandoned"]?.lowercase() == "yes") return null
    if (elementTags["lit"]?.lowercase() == "no") return null
    if (elementTags["operational_status"]?.lowercase() in INACTIVE_LAMP_OPERATIONAL_STATUSES) return null

    return LatLng(latitude = latitude, longitude = longitude)
}