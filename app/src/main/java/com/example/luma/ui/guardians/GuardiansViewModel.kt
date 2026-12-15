package com.example.luma.ui.guardians

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.luma.data.local.auth.AuthRepository
import com.example.luma.data.local.auth.LumaUser
import com.example.luma.data.local.guardian.AddGuardianResult
import com.example.luma.data.local.guardian.Guarded
import com.example.luma.data.local.guardian.GuardedResult
import com.example.luma.data.local.guardian.Guardian
import com.example.luma.data.local.guardian.GuardianRequest
import com.example.luma.data.local.guardian.GuardiansRepository
import com.example.luma.data.local.guardian.GuardiansResult
import com.example.luma.data.local.guardian.PendingRequestsResult
import com.example.luma.data.local.guardian.sortWithFavoritesFirst
import com.example.luma.data.local.walk.Walk
import com.example.luma.data.local.walk.WalkRepository
import com.example.luma.data.local.walk.WalksUpdateResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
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
    val isPendingRequestsDialogOpen: Boolean = false,
    val pendingDeleteLinkId: String? = null
)

class GuardiansViewModel(
    private val guardiansRepository: GuardiansRepository,
    private val walkRepository: WalkRepository,
    private val authRepository: AuthRepository
) : ViewModel() {

    val currentUser: StateFlow<LumaUser?> = authRepository.currentUser

    private val _state = MutableStateFlow(GuardiansUiState())
    val state: StateFlow<GuardiansUiState> = _state.asStateFlow()

    val pendingRequests: StateFlow<List<GuardianRequest>> =
        guardiansRepository.pendingRequestsResult
            .map { result ->
                when (result){
                    is PendingRequestsResult.Success -> result.requests
                    else -> emptyList()
                }
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList()
            )

    val guardedWalks: StateFlow<List<Walk>> =
        walkRepository.guardedWalksResult
            .map { result ->
                when(result){
                    is WalksUpdateResult.Success -> result.walks
                    else -> emptyList()
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList()
            )
    val guardiansResult: StateFlow<GuardiansResult> = guardiansRepository.guardiansResult
    val guardians: StateFlow<List<Guardian>> =
        guardiansResult
            .map { result ->
                when (result) {
                    is GuardiansResult.Success -> result.guardians
                    else -> emptyList()
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList()
            )

    val guarded: StateFlow<List<GuardedUiItemState>> =
        combine(guardiansRepository.guardedResult, guardedWalks) { guardedResult, guardedWalks ->

            if(guardedResult !is GuardedResult.Success){
                return@combine emptyList<GuardedUiItemState>()
            }

            val mapped = guardedResult.guarded.map { person ->
                val walk = guardedWalks.firstOrNull { it.walkerId == person.walkerId }
                GuardedUiItemState(
                    walkerId = person.walkerId,
                    fullName = person.fullName,
                    linkId = person.linkId,
                    activeWalkId = walk?.id,
                    isFavorite = person.isFavorite,
                    hasActiveWalk = walk != null,
                    hasActiveSos = walk != null && walk.sosActive,
                    photoBase64 = person.photoBase64
                )
            }
            mapped.sortedWith(
                compareByDescending<GuardedUiItemState> { it.hasActiveSos }
                    .thenByDescending { it.isFavorite }
                    .thenBy { it.fullName.lowercase() }
            )
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            emptyList()
        )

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

    fun onRequestRemoveGuardian(linkId: String) {
        _state.update { it.copy(pendingDeleteLinkId = linkId) }
    }

    fun onDismissRemoveGuardian() {
        _state.update { it.copy(pendingDeleteLinkId = null) }
    }

    fun onSetGuardianFavorite(linkId: String, isFavorite: Boolean) {
        viewModelScope.launch {
            guardiansRepository.setFavorite(
                linkId = linkId,
                isWalkerSide = true,
                isFavorite = isFavorite
            )
        }
    }

    fun onSetGuardedFavorite(linkId: String, isFavorite: Boolean) {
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
            _state.update { it.copy(pendingDeleteLinkId = null) }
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
