package com.example.luma.data.local.map.route
import com.example.luma.data.local.map.LightingResult

data class RouteWithLighting(
    val route: Route,
    val lightingResult: LightingResult
)