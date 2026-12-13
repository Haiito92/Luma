package com.example.luma.data.local.map

import com.example.luma.data.local.location.LatLng

data class BoundingBox(
    // Order matters !! don't change it. It's mainly for Overpass Api
    val south: Double,
    val west: Double,
    val north: Double,
    val east: Double
){
    companion object {
        fun fromPoints(points: List<LatLng>): BoundingBox {
            require(points.isNotEmpty()) {
                "Cannot create a bounding box from an empty list"
            }

            return BoundingBox(
                south = points.minOf { it.latitude },
                west = points.minOf { it.longitude },
                north = points.maxOf { it.latitude },
                east = points.maxOf { it.longitude }
            )
        }
    }
}
