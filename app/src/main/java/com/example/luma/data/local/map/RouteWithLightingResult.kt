package com.example.luma.data.local.map

import com.example.luma.data.local.map.route.RouteWithLighting

sealed interface RouteWithLightingResult {
    data class Success(
        val route: RouteWithLighting
    ) : RouteWithLightingResult

    data object NoRoute : RouteWithLightingResult
    data object NoConnection : RouteWithLightingResult
    data object ServiceUnavailable : RouteWithLightingResult
}