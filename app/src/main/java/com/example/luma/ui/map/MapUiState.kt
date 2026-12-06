package com.example.luma.ui.map

import com.example.luma.data.local.Place
import com.example.luma.data.local.Route
import com.example.luma.data.local.guardian.Guardian
import com.example.luma.data.local.walk.Walk

sealed interface RouteStatus{
    object Idle : RouteStatus
    object Loading : RouteStatus
    object NoLocation : RouteStatus
    object NoRoute : RouteStatus
    object NoConnection : RouteStatus
    object Failed : RouteStatus
    data class Ready(val route: Route) : RouteStatus
}

sealed interface MapUiState{
    data class SelectingDestination(
        val query: String = "",
        val matches: List<Place>,
        val selectedDestination: Place? = null,
        val routeStatus: RouteStatus = RouteStatus.Idle,
        val selectedGuardians: MutableList<Guardian> = mutableListOf()
    ) : MapUiState {
        val readyRoute: Route? get() = (routeStatus as? RouteStatus.Ready)?.route
        val canConfirm: Boolean get() = selectedDestination != null && readyRoute != null
    }

    data class WalkInProgress(
        val walk: Walk,
        val walkConfirmationDialogType: WalkConfirmationDialogType = WalkConfirmationDialogType.None
    ) : MapUiState
}

enum class WalkConfirmationDialogType{
    None,
    Cancel,
    Finish
}

fun MapUiState.routeOrNull(): Route? {
    return when (this){
        is MapUiState.SelectingDestination -> (routeStatus as? RouteStatus.Ready)?.route
        is MapUiState.WalkInProgress -> walk.route
    }
}

fun MapUiState.destinationOrNull(): Place? = when (this) {
    is MapUiState.SelectingDestination -> selectedDestination
    is MapUiState.WalkInProgress -> walk.destination
}