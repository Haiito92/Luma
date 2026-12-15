package com.example.luma.ui.map

import com.example.luma.data.local.map.LightingResult
import com.example.luma.data.local.map.Place
import com.example.luma.data.local.map.route.Route
import com.example.luma.data.local.map.route.RouteLighting
import com.example.luma.data.local.map.route.RouteWithLighting
import com.example.luma.data.local.walk.Walk

sealed interface RouteStatus{
    object Idle : RouteStatus
    object Loading : RouteStatus
    object NoLocation : RouteStatus
    object NoRoute : RouteStatus
    object NoConnection : RouteStatus
    object Failed : RouteStatus
    data class Ready(
        val routes: List<RouteWithLighting>,
        val selectedRouteIndex: Int = 0,
        val hasUserSelectedRoute: Boolean = false
    ) : RouteStatus {
        val selectedRouteWithLighting: RouteWithLighting
            get() = routes.getOrElse(selectedRouteIndex) { routes.first() }
    }
}

sealed interface MapUiState{
    data class SelectingDestination(
        val query: String = "",
        val matches: List<Place>,
        val selectedDestination: Place? = null,
        val routeStatus: RouteStatus = RouteStatus.Idle,
    ) : MapUiState {
        val readyRoute: Route?
            get() = (routeStatus as? RouteStatus.Ready)
                ?.selectedRouteWithLighting?.route

        val lightingResult: LightingResult
            get() = when (val status = routeStatus) {
                is RouteStatus.Ready -> status.selectedRouteWithLighting.lightingResult
                else -> LightingResult.Unavailable
            }

        val canConfirm: Boolean
            get() = selectedDestination != null && readyRoute != null
    }

    data class WalkInProgress(
        val walk: Walk,
        val walkConfirmationDialogType: WalkConfirmationDialogType = WalkConfirmationDialogType.None
    ) : MapUiState
}

enum class WalkConfirmationDialogType{
    None,
    Cancel,
    Finish,
    CancelSos
}

fun MapUiState.routeOrNull(): Route? = when (this) {
    is MapUiState.SelectingDestination -> readyRoute
    is MapUiState.WalkInProgress -> walk.route
}

fun MapUiState.destinationOrNull(): Place? = when (this) {
    is MapUiState.SelectingDestination -> selectedDestination
    is MapUiState.WalkInProgress -> walk.destination
}

fun MapUiState.alternativeRoutes(): List<Route> = when (this) {
    is MapUiState.SelectingDestination -> {
        val status = routeStatus as? RouteStatus.Ready ?: return emptyList()
        status.routes.mapIndexedNotNull { index, item ->
            if (index != status.selectedRouteIndex) item.route else null
        }
    }
    is MapUiState.WalkInProgress -> emptyList()
}

fun MapUiState.selectedRouteLightingOrNull(): RouteLighting? = when (this) {
    is MapUiState.SelectingDestination -> (lightingResult as? LightingResult.Available)?.lighting
    is MapUiState.WalkInProgress -> null
}

internal fun findRecommendedLitRouteIndex(routes: List<RouteWithLighting>): Int {
    if (routes.size <= 1) return 0
    val scored = routes.mapIndexedNotNull { index, item ->
        val lighting = (item.lightingResult as? LightingResult.Available)?.lighting
            ?: return@mapIndexedNotNull null
        Triple(index, lighting, item.route.durationSeconds)
    }
    if (scored.isEmpty()) return 0

    val hasMeaningfulData = scored.any { (_, lighting, _) ->
        lighting.litDistanceMeters > 0.0 || lighting.unlitDistanceMeters > 0.0
    }
    if (!hasMeaningfulData) return 0

    var best = scored.first()
    for (candidate in scored.drop(1)) {
        val bestScore = best.second.litPercentage - best.second.unlitPercentage * 0.5
        val candidateScore = candidate.second.litPercentage - candidate.second.unlitPercentage * 0.5
        val diff = candidateScore - bestScore
        if (diff > 1.0 || (diff >= -1.0 && candidate.third < best.third)) {
            best = candidate
        }
    }
    return best.first
}