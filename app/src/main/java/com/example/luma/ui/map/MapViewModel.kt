package com.example.luma.ui.map

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.luma.data.local.location.LocationRepository
import com.example.luma.data.local.map.LightingResult
import com.example.luma.data.local.map.MapRepository
import com.example.luma.data.local.map.Place
import com.example.luma.data.local.map.RouteResult
import com.example.luma.data.local.map.SearchResult
import com.example.luma.data.local.map.route.RouteWithLighting
import com.example.luma.data.local.walk.StartWalkResult
import com.example.luma.data.local.location.UserLocation
import com.example.luma.data.local.guardian.Guardian
import com.example.luma.data.local.guardian.GuardiansRepository
import com.example.luma.data.local.guardian.GuardiansResult
import com.example.luma.data.local.guardian.InvitationAlert
import com.example.luma.data.local.guardian.PendingRequestsResult
import com.example.luma.data.local.heading.HeadingRepository
import com.example.luma.data.local.map.RouteWithLightingResult
import com.example.luma.data.local.walk.CancelSosResult
import com.example.luma.data.local.walk.SendSosResult
import com.example.luma.data.local.walk.WalkRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

class MapViewModel(
    private val mapRepository: MapRepository,
    private val locationRepository: LocationRepository,
    private val headingRepository: HeadingRepository,
    private val walkRepository: WalkRepository,
    private val guardiansRepository: GuardiansRepository
) : ViewModel() {

    val userLocation: StateFlow<UserLocation?> = locationRepository.userLocation
    val heading: StateFlow<Float?> = headingRepository.heading

    val cameraCenterTrigger: StateFlow<Int> = locationRepository.debugLocationVersion

    private val _selectionState = MutableStateFlow<MapUiState>(MapUiState.SelectingDestination("", listOf()))

    private val _walkConfirmation = MutableStateFlow<WalkConfirmationDialogType>(
        WalkConfirmationDialogType.None)


    val guardiansResult: StateFlow<GuardiansResult> = guardiansRepository.guardiansResult

    val pendingInvitationsCount: StateFlow<Int> =
        guardiansRepository.pendingRequestsResult
            .map { result -> (result as? PendingRequestsResult.Success)?.requests?.size ?: 0 }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = 0
            )

    val invitationAlert: StateFlow<InvitationAlert?> = guardiansRepository.latestInvitationAlert

    val state: StateFlow<MapUiState> = combine(
        _selectionState,
        walkRepository.activeWalk,
        _walkConfirmation
    ) { selection, walk, walkConfirmation ->
        if (walk != null) MapUiState.WalkInProgress(walk, walkConfirmation) else selection
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = walkRepository.activeWalk.value
            ?.let { MapUiState.WalkInProgress(it) }
            ?: _selectionState.value
    )

    private var searchJob: Job? = null

    private var routeJob: Job? = null

    init {
        viewModelScope.launch {
            locationRepository.debugLocationVersion.drop(1).collect {
                searchJob?.cancel()
                routeJob?.cancel()
                _selectionState.value = MapUiState.SelectingDestination(
                    query = "",
                    matches = emptyList(),
                    selectedDestination = null,
                    routeStatus = RouteStatus.Idle
                )
            }
        }
    }

    override fun onCleared() {
        headingRepository.stopListening()
        super.onCleared()
    }

    fun onQueryChange(newQuery: String){
        // We do a first update for the text to not lag
        _selectionState.update { current ->
            if (current is MapUiState.SelectingDestination) {
                current.copy(query = newQuery, selectedDestination = null, routeStatus = RouteStatus.Idle)
            } else {
                current
            }
        }

        searchJob?.cancel()

        if (!mapRepository.isSearchable(newQuery)) {
            updateMatches(emptyList())     // clear the suggestions right away, no waiting
            return
        }

        // Start a new search, after a pause
        searchJob = viewModelScope.launch {
            delay(500.milliseconds)
            val result = mapRepository.search(newQuery)
            when (result) {
                is SearchResult.Success -> updateMatches(result.places)
                is SearchResult.NoConnection -> { /* TODO SHOW ERROR MESSAGE */ }
                is SearchResult.ServiceUnavailable -> { /* TODO SHOW ERROR MESSAGE */ }
                is SearchResult.NoUserLocation -> { /* TODO SHOW ERROR MESSAGE */ }
            }
        }
    }

    private fun updateMatches(matches: List<Place>) {
        _selectionState.update { current ->
            if (current is MapUiState.SelectingDestination) current.copy(matches = matches)
            else current
        }
    }

    fun onMatchSelected(match: Place){
        routeJob?.cancel()

        val currentUserLocation = userLocation.value

        _selectionState.update { current ->
            if (current is MapUiState.SelectingDestination) {
                current.copy(
                    query = match.name,
                    matches = emptyList(),
                    selectedDestination = match,
                    routeStatus = if(currentUserLocation == null) RouteStatus.NoLocation else RouteStatus.Loading)
            } else {
                current
            }
        }

        if (currentUserLocation == null) return

        routeJob = viewModelScope.launch {
            val routeResult = mapRepository.routeCandidates(currentUserLocation.latLng, match.latLng)

            if (routeResult !is RouteResult.Success) {
                val failureStatus = when (routeResult) {
                    is RouteResult.NoRoute -> RouteStatus.NoRoute
                    is RouteResult.NoConnection -> RouteStatus.NoConnection
                    is RouteResult.ServiceUnavailable -> RouteStatus.Failed
                    is RouteResult.Success -> return@launch
                }
                _selectionState.update { current ->
                    if (current is MapUiState.SelectingDestination && current.selectedDestination == match) {
                        current.copy(routeStatus = failureStatus)
                    } else {
                        current
                    }
                }
                return@launch
            }

            val initialRoutes = listOf(
                RouteWithLighting(
                    route = routeResult.route,
                    lightingResult = LightingResult.Loading
                )
            )

            _selectionState.update { current ->
                if (current is MapUiState.SelectingDestination && current.selectedDestination == match) {
                    current.copy(
                        routeStatus = RouteStatus.Ready(
                            routes = initialRoutes,
                            selectedRouteIndex = 0,
                            hasUserSelectedRoute = false
                        )
                    )
                } else {
                    current
                }
            }

            val finalOptions = mapRepository.computeRecommendedRouteOptions(
                routeResult.alternatives
            )

            _selectionState.update { current ->
                if (current is MapUiState.SelectingDestination &&
                    current.selectedDestination == match
                ) {
                    val prevReady = current.routeStatus as? RouteStatus.Ready

                    // Preserve the user's selection if that route is still available.
                    val previouslySelectedRoute = prevReady
                        ?.routes
                        ?.getOrNull(prevReady.selectedRouteIndex)
                        ?.route

                    val preservedIndex = previouslySelectedRoute?.let { selectedRoute ->
                        finalOptions.indexOfFirst { it.route == selectedRoute }
                    } ?: -1

                    val selectionWasPreserved = preservedIndex >= 0

                    current.copy(
                        routeStatus = RouteStatus.Ready(
                            routes = finalOptions,
                            selectedRouteIndex = if (selectionWasPreserved) {
                                preservedIndex
                            } else {
                                0
                            },
                            hasUserSelectedRoute = selectionWasPreserved &&
                                    prevReady?.hasUserSelectedRoute == true
                        )
                    )
                } else {
                    current
                }
            }
        }
    }

    fun onRouteAlternativeSelected(index: Int) {
        _selectionState.update { current ->
            if (current is MapUiState.SelectingDestination && current.routeStatus is RouteStatus.Ready) {
                if (index in current.routeStatus.routes.indices) {
                    current.copy(
                        routeStatus = current.routeStatus.copy(
                            selectedRouteIndex = index,
                            hasUserSelectedRoute = true
                        )
                    )
                } else {
                    current
                }
            } else {
                current
            }
        }
    }

    fun onDestinationConfirmed(selectedGuardians: List<Guardian>) {
        val currentState = _selectionState.value as? MapUiState.SelectingDestination ?: return;
        val destination = currentState.selectedDestination ?: return
        val readyRoute = currentState.readyRoute ?: return

        viewModelScope.launch {
            when (val result = walkRepository.startWalk(destination, readyRoute, selectedGuardians)) {
                is StartWalkResult.Started -> { /* TODO Handle this case */ }
                is StartWalkResult.AlreadyInProgress -> { /* TODO Handle this case */ }
                is StartWalkResult.InvalidRoute -> { /* TODO Handle this case */ }
                is StartWalkResult.NotSignedIn -> { /* TODO Handle this case */ }
                is StartWalkResult.Failed -> { /* TODO Handle this case */ }
            }
        }
    }

    fun onWalkCanceled(){
        viewModelScope.launch {
            walkRepository.cancelWalk()
        }
    }

    fun onWalkFinished(){
        viewModelScope.launch {
            walkRepository.finishWalk()
        }
    }

    fun onSosSent(){
        viewModelScope.launch {
            when(val result = walkRepository.sendSos()){
                SendSosResult.Success -> { /* TODO */  }
                SendSosResult.AlreadySent -> { /* TODO */ }
                SendSosResult.NoActiveWalk -> { /* TODO */ }
                SendSosResult.Failed -> { /* TODO */ }
            }
        }
    }

    fun onSosCancel(){
        viewModelScope.launch {
            when(val result = walkRepository.cancelSos()){
                CancelSosResult.Success -> { /* TODO */  }
                CancelSosResult.SosNotActive -> { /* TODO */ }
                CancelSosResult.NoActiveWalk -> { /* TODO */ }
                CancelSosResult.Failed -> { /* TODO */ }
            }
        }
    }

    fun onRequestConfirmation(walkConfirmationDialogType: WalkConfirmationDialogType){
        _walkConfirmation.value = walkConfirmationDialogType
    }

    fun onDismissConfirmation(){
        _walkConfirmation.value = WalkConfirmationDialogType.None
    }

    fun startHeadingUpdates() {
        headingRepository.startListening()
    }

    fun stopHeadingUpdates() {
        headingRepository.stopListening()

    }

    fun onDismissInvitationAlert() {
        guardiansRepository.dismissInvitationAlert()
    }
}