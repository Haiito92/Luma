package com.example.luma.utils

import com.example.luma.data.local.location.LatLng
import com.example.luma.data.local.map.route.LightingStatus
import com.example.luma.data.local.map.route.Route
import com.example.luma.data.local.map.route.RouteLighting
import com.example.luma.data.local.location.UserLocation
import org.maplibre.spatialk.geojson.BoundingBox

fun UserLocation?.toGeoJson(): String =
    this?.latLng?.toPointGeoJson() ?: """{"type":"FeatureCollection","features":[]}"""

fun LatLng?.toPointGeoJson(): String =
    if (this == null) {
        """{"type":"FeatureCollection","features":[]}"""
    } else {
        """{"type":"Feature","geometry":{"type":"Point","coordinates":[$longitude,$latitude]},"properties":{}}"""
    }

fun Route?.toGeoJson(): String =
    if (this == null || points.size < 2) {
        """{"type":"FeatureCollection","features":[]}"""
    } else {
        val coordinates = points.joinToString(",") { "[${it.longitude},${it.latitude}]" }
        """{"type":"Feature","geometry":{"type":"LineString","coordinates":[$coordinates]},"properties":{}}"""
    }

fun Route.toBoundingBox(): BoundingBox {
    val lats = points.map { it.latitude }
    val lngs = points.map { it.longitude }
    return BoundingBox(
        west = lngs.min(),
        south = lats.min(),
        east = lngs.max(),
        north = lats.max()
    )
}

fun List<Route>.toMultiRouteGeoJson(): String {
    val validRoutes = filter { it.points.size >= 2 }
    if (validRoutes.isEmpty()) {
        return """{"type":"FeatureCollection","features":[]}"""
    }
    val features = validRoutes.joinToString(",") { route ->
        val coordinates = route.points.joinToString(",") { "[${it.longitude},${it.latitude}]" }
        """{"type":"Feature","geometry":{"type":"LineString","coordinates":[$coordinates]},"properties":{}}"""
    }
    return """{"type":"FeatureCollection","features":[$features]}"""
}

fun List<Route>.toCombinedBoundingBox(): BoundingBox? {
    val allPoints = filter { it.points.size >= 2 }.flatMap { it.points }
    if (allPoints.isEmpty()) return null
    val lats = allPoints.map { it.latitude }
    val lngs = allPoints.map { it.longitude }
    return BoundingBox(
        west = lngs.min(),
        south = lats.min(),
        east = lngs.max(),
        north = lats.max()
    )
}

fun RouteLighting?.segmentsToGeoJson(targetStatus: LightingStatus): String {
    val matchingSegments = this?.segments
        ?.filter { it.status == targetStatus && it.points.size >= 2 }
        .orEmpty()
    if (matchingSegments.isEmpty()) {
        return """{"type":"FeatureCollection","features":[]}"""
    }
    val features = matchingSegments.joinToString(",") { segment ->
        val coordinates = segment.points.joinToString(",") { "[${it.longitude},${it.latitude}]" }
        """{"type":"Feature","geometry":{"type":"LineString","coordinates":[$coordinates]},"properties":{}}"""
    }
    return """{"type":"FeatureCollection","features":[$features]}"""
}