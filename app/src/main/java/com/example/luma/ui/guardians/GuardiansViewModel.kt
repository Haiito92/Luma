package com.example.luma.ui.guardians

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.luma.data.local.guardian.AddGuardianResult
import com.example.luma.data.local.guardian.Guarded
import com.example.luma.data.local.guardian.GuardedResult
import com.example.luma.data.local.guardian.Guardian
import com.example.luma.data.local.guardian.GuardianRequest
import com.example.luma.data.local.guardian.GuardiansRepository
import com.example.luma.data.local.guardian.GuardiansResult
import com.example.luma.data.local.guardian.PendingRequestsResult
import com.example.luma.data.local.guardian.sortWithFavoritesFirst
import com.example.luma.data.local.walk.SosWalk
import com.example.luma.data.local.walk.SosWalksUpdateResult
import com.example.luma.data.local.walk.WalkRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class GuardiansTab {
    Guardians,
    Guarded
}

data class GuardiansUiState(
    val selectedTab: GuardiansTab = GuardiansTab.Guardians,
    val isAddGuardianDialogOpen: Boolean = false,
    val isAddingGuardian: Boolean = false,
    val addGuardianError: String? = null,
    val isPendingRequestsDialogOpen: Boolean = false
)

class GuardiansViewModel(
    private val guardiansRepository: GuardiansRepository,
    private val walkRepository: WalkRepository
) : ViewModel() {

    private val _state = MutableStateFlow(GuardiansUiState())
    val state: StateFlow<GuardiansUiState> = _state.asStateFlow()

    private val _pendingRequests = MutableStateFlow<List<GuardianRequest>>(emptyList())
    val pendingRequests: StateFlow<List<GuardianRequest>> = _pendingRequests.asStateFlow()

    private val _sosWalks = MutableStateFlow<List<SosWalk>>(emptyList())
    private val _guardians = MutableStateFlow<List<Guardian>>(emptyList())
    val guardians: StateFlow<List<Guardian>> = _guardians.asStateFlow()

    private val _guarded = MutableStateFlow<List<Guarded>>(emptyList())

    val guarded: StateFlow<List<GuardedUiItemState>> =
        combine(_guarded, _sosWalks) { guardedPeople, sosWalks ->
            val mapped = guardedPeople.map { person ->
                val sosWalk = sosWalks.firstOrNull { it.walkerId == person.walkerId }
                GuardedUiItemState(
                    walkerId = person.walkerId,
                    fullName = person.fullName,
                    linkId = person.linkId,
                    sosWalkId = sosWalk?.walkId,
                    isFavorite = person.isFavorite
                )
            }
            sortWithFavoritesFirst(mapped, { it.isFavorite }, { it.fullName })
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            emptyList()
        )

    init {
        viewModelScope.launch {
            guardiansRepository.guardiansUpdates().collect { result ->
                if (result is GuardiansResult.Success) {
                    _guardians.value = result.guardians
                }
            }
        }

        viewModelScope.launch {
            guardiansRepository.guardedUpdates().collect { result ->
                if (result is GuardedResult.Success) {
                    _guarded.value = result.guarded
                }
            }
        }

        viewModelScope.launch {
            guardiansRepository.pendingRequestsUpdates().collect { result ->
                if (result is PendingRequestsResult.Success) {
                    _pendingRequests.value = result.requests
                }
            }
        }

        viewModelScope.launch {
            walkRepository.sosWalksUpdates().collect { result ->
                if (result is SosWalksUpdateResult.Success) {
                    _sosWalks.value = result.sosWalks
                }
            }
        }
    }

    fun onTabSelected(tab: GuardiansTab) {
        _state.update { it.copy(selectedTab = tab) }
    }

    fun onOpenAddGuardian() {
        _state.update {
            it.copy(
                isAddGuardianDialogOpen = true,
                isAddingGuardian = false,
                addGuardianError = null
            )
        }
    }

    fun onDismissAddGuardian() {
        _state.update {
            it.copy(
                isAddGuardianDialogOpen = false,
                isAddingGuardian = false,
                addGuardianError = null
            )
        }
    }

    fun onAddGuardian(guardianEmail: String) {
        if (guardianEmail.isBlank()) {
            _state.update { it.copy(addGuardianError = "Please enter an email address.") }
            return
        }

        _state.update { it.copy(isAddingGuardian = true, addGuardianError = null) }

        viewModelScope.launch {
            val result = guardiansRepository.addGuardianRequest(guardianEmail)
            val error = when (result) {
                AddGuardianResult.Sent -> null
                AddGuardianResult.UserNotFound -> "No user found with this email."
                AddGuardianResult.CannotAddSelf -> "You cannot add yourself as a guardian."
                AddGuardianResult.AlreadyAdded -> "This guardian has already been added."
                AddGuardianResult.NoConnection -> "No internet connection."
                AddGuardianResult.NotSignedIn -> "You must be signed in."
                AddGuardianResult.Failed -> "Failed to send request. Please try again."
            }

            if (error == null) {
                _state.update {
                    it.copy(
                        selectedTab = GuardiansTab.Guardians,
                        isAddGuardianDialogOpen = false,
                        isAddingGuardian = false,
                        addGuardianError = null
                    )
                }
            } else {
                _state.update {
                    it.copy(
                        isAddingGuardian = false,
                        addGuardianError = error
                    )
                }
            }
        }
    }

    fun onOpenPendingRequests() {
        _state.update { it.copy(isPendingRequestsDialogOpen = true) }
    }

    fun onDismissPendingRequests() {
        _state.update { it.copy(isPendingRequestsDialogOpen = false) }
    }

    fun onSetGuardianFavorite(linkId: String, isFavorite: Boolean) {
        _guardians.update { current ->
            sortWithFavoritesFirst(
                items = current.map { guardian ->
                    if (guardian.linkId == linkId) guardian.copy(isFavorite = isFavorite) else guardian
                },
                isFavorite = { it.isFavorite },
                name = { it.fullName }
            )
        }

        viewModelScope.launch {
            guardiansRepository.setFavorite(
                linkId = linkId,
                isWalkerSide = true,
                isFavorite = isFavorite
            )
        }
    }

    fun onSetGuardedFavorite(linkId: String, isFavorite: Boolean) {
        _guarded.update { current ->
            sortWithFavoritesFirst(
                items = current.map { guardedPerson ->
                    if (guardedPerson.linkId == linkId) guardedPerson.copy(isFavorite = isFavorite) else guardedPerson
                },
                isFavorite = { it.isFavorite },
                name = { it.fullName }
            )
        }

        viewModelScope.launch {
            guardiansRepository.setFavorite(
                linkId = linkId,
                isWalkerSide = false,
                isFavorite = isFavorite
            )
        }
    }

    fun onRemoveGuardian(linkId: String) {
        viewModelScope.launch {
            guardiansRepository.removeGuardianLink(linkId)
        }
    }

    fun onAcceptGuardianRequest(linkId: String) {
        viewModelScope.launch {
            guardiansRepository.acceptGuardianRequest(linkId)
        }
    }

    fun onDeclineGuardianRequest(linkId: String) {
        viewModelScope.launch {
            guardiansRepository.declineGuardianRequest(linkId)
        }
    }
}
