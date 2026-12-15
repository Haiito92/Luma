package com.example.luma.data.local.map

import com.example.luma.data.local.map.route.Route

sealed interface RouteResult {
    data class Success(
        val route: Route,
        val alternatives: List<Route> = listOf(route)
    ) : RouteResult
    data object NoRoute : RouteResult
    data object NoConnection : RouteResult
    data object ServiceUnavailable : RouteResult
}