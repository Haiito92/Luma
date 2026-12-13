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
    data class Ready(val routeWithLighting: RouteWithLighting) : RouteStatus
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
                ?.routeWithLighting?.route

        val lightingResult: LightingResult
            get() = when (val status = routeStatus) {
                is RouteStatus.Ready -> status.routeWithLighting.lightingResult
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