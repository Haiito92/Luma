package com.example.luma.ui.map

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.luma.data.local.LocationRepository
import com.example.luma.data.local.MapRepository
import com.example.luma.data.local.Place
import com.example.luma.data.local.RouteResult
import com.example.luma.data.local.SearchResult
import com.example.luma.data.local.walk.StartWalkResult
import com.example.luma.data.local.UserLocation
import com.example.luma.data.local.auth.AuthRepository
import com.example.luma.data.local.guardian.Guardian
import com.example.luma.data.local.guardian.GuardiansRepository
import com.example.luma.data.local.guardian.GuardiansResult
import com.example.luma.data.local.guardian.InvitationAlert
import com.example.luma.data.local.guardian.PendingRequestsResult
import com.example.luma.data.local.walk.SosResult
import com.example.luma.data.local.walk.Walk
import com.example.luma.data.local.walk.WalkRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

class MapViewModel(
    private val mapRepository: MapRepository,
    private val locationRepository: LocationRepository,
    private val walkRepository: WalkRepository,
    private val guardiansRepository: GuardiansRepository
) : ViewModel() {

    private val _userLocation = MutableStateFlow<UserLocation?>(null)
    val userLocation: StateFlow<UserLocation?> = _userLocation.asStateFlow()

    private val _selectionState = MutableStateFlow<MapUiState>(MapUiState.SelectingDestination("", listOf()))

    private val _walkConfirmation = MutableStateFlow<WalkConfirmationDialogType>(
        WalkConfirmationDialogType.None)

    private val _guardians = MutableStateFlow<List<Guardian>>(emptyList())
    val guardians: StateFlow<List<Guardian>> = _guardians.asStateFlow()

    private val _pendingInvitationsCount = MutableStateFlow(0)
    val pendingInvitationsCount: StateFlow<Int> = _pendingInvitationsCount.asStateFlow()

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


    private var locationJob: Job? = null
    private var searchJob: Job? = null

    private var routeJob: Job? = null

    init {
        viewModelScope.launch {
            guardiansRepository.guardiansUpdates().collect { result ->
                when(result){
                    is GuardiansResult.Success -> {
                        _guardians.value = result.guardians
                    }
                    is GuardiansResult.Failed -> {
                        Log.d("MapViewModel", "Failed to find guardians.")
                    }
                    is GuardiansResult.NotSignIn -> {
                        Log.d("MapViewModel", "Not signed in, can't find guardians.")
                    }
                }
            }
        }

        viewModelScope.launch {
            guardiansRepository.pendingRequestsUpdates().collect { result ->
                when (result) {
                    is PendingRequestsResult.Success -> {
                        _pendingInvitationsCount.value = result.requests.size
                    }
                    is PendingRequestsResult.NotSignIn -> {
                        _pendingInvitationsCount.value = 0
                    }
                    is PendingRequestsResult.Failed -> Unit
                }
            }
        }
    }

    fun onDismissInvitationAlert() {
        guardiansRepository.dismissInvitationAlert()
    }

    fun onLocationPermissionResult(granted: Boolean) {
        if (granted && locationJob == null) {
            locationJob = viewModelScope.launch {
                locationRepository.locationUpdates()
                    .collect { position -> _userLocation.value = position }
            }
        }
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

        val currentUserLocation = _userLocation.value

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
            delay(500.milliseconds)
            val routeResult = mapRepository.route(currentUserLocation.latLng, match.latLng)

            val routeStatus = when (routeResult){
                is RouteResult.Success -> RouteStatus.Ready(routeResult.route)
                is RouteResult.NoRoute -> RouteStatus.NoRoute
                is RouteResult.NoConnection -> RouteStatus.NoConnection
                is RouteResult.ServiceUnavailable -> RouteStatus.Failed
            }

            _selectionState.update { current ->
                // ignore a late answer for a place the user has since changed
                if (current is MapUiState.SelectingDestination && current.selectedDestination == match)
                    current.copy(routeStatus = routeStatus)
                else current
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
                SosResult.Success -> { /* TODO */  }
                SosResult.AlreadySent -> { /* TODO */ }
                SosResult.NoActiveWalk -> { /* TODO */ }
                SosResult.Failed -> { /* TODO */ }
            }
        }
    }

    fun onRequestConfirmation(walkConfirmationDialogType: WalkConfirmationDialogType){
        _walkConfirmation.value = walkConfirmationDialogType
    }

    fun onDismissConfirmation(){
        _walkConfirmation.value = WalkConfirmationDialogType.None
    }
}