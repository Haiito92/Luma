package com.example.luma.data.remote.osmr
import kotlinx.serialization.Serializable

@Serializable
data class OsrmResponse(
    val code: String,
    val routes: List<OsrmRoute> = emptyList())

@Serializable
data class OsrmRoute(
    val distance: Double,
    val duration: Double,
    val geometry: OsrmGeometry,
    val legs: List<OsrmLeg> = emptyList())

@Serializable
data class OsrmGeometry(
    val coordinates: List<List<Double>>)   // each item: [longitude, latitude]

@Serializable
data class OsrmLeg(
    val distance: Double,
    val duration: Double,
    val steps: List<OsrmStep> = emptyList()
)

@Serializable
data class OsrmStep(
    val distance: Double,
    val duration: Double,
    val name: String = "",
    val maneuver: OsrmManeuver
)

@Serializable
data class OsrmManeuver(
    val type: String,
    val modifier: String? = null,
    val location: List<Double>,
    val bearingBefore: Int? = null,
    val bearingAfter: Int? = null
)