package com.example.luma.data.remote.overpass
import kotlinx.serialization.Serializable

@Serializable
data class OverpassResponse(
    val elements: List<OverpassElement>
)

@Serializable
data class OverpassElement(
    val type: String,
    val id: Long,
    val lat: Double? = null,
    val lon: Double? = null,
    val tags: Map<String, String>? = null,
    val geometry: List<OverpassCoordinate>? = null
)

@Serializable
data class OverpassCoordinate(
    val lat: Double,
    val lon: Double
)