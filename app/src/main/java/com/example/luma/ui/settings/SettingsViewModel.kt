package com.example.luma.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.luma.data.local.SettingsRepository
import com.example.luma.data.local.auth.AuthRepository
import com.example.luma.data.local.auth.DeleteAccountResult
import com.example.luma.data.local.location.DebugLocationPreset
import com.example.luma.data.local.location.LocationRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val authRepository: AuthRepository,
    private val locationRepository: LocationRepository
) : ViewModel() {
    val shareLocation: StateFlow<Boolean> = settingsRepository.shareLocation
    val nightMode: StateFlow<Boolean> = settingsRepository.nightMode
    val colorBlindnessOptions: List<String> = settingsRepository.colorBlindnessOptions
    val selectedColorBlindness: StateFlow<String> = settingsRepository.selectedColorBlindness

    val activeDebugLocation: StateFlow<DebugLocationPreset?> = locationRepository.debugLocation

    private val _isDebugDialogOpen = MutableStateFlow(false)
    val isDebugDialogOpen: StateFlow<Boolean> = _isDebugDialogOpen.asStateFlow()

    private val _isDeletingAccount = MutableStateFlow(false)
    val isDeletingAccount: StateFlow<Boolean> = _isDeletingAccount.asStateFlow()

    private val _deleteAccountError = MutableStateFlow<String?>(null)
    val deleteAccountError: StateFlow<String?> = _deleteAccountError.asStateFlow()

    fun onShareLocationChanged(enabled: Boolean) {
        settingsRepository.setShareLocation(enabled)
    }

    fun onNightModeChanged(enabled: Boolean) {
        settingsRepository.setNightMode(enabled)
    }

    fun onColorBlindnessSelected(option: String) {
        settingsRepository.setColorBlindness(option)
    }

    fun onLogOut() {
        authRepository.logout()
    }

    fun onOpenDebugLocationDialog() {
        _isDebugDialogOpen.value = true
    }

    fun onDismissDebugLocationDialog() {
        _isDebugDialogOpen.value = false
    }

    fun onSelectBerlinDebugLocation() {
        locationRepository.enableBerlinDebugLocation()
        _isDebugDialogOpen.value = false
    }

    fun onUseRealDeviceGps() {
        locationRepository.clearDebugLocation()
        _isDebugDialogOpen.value = false
    }

    fun onDeleteAccount() {
        if (_isDeletingAccount.value) return
        _isDeletingAccount.value = true
        _deleteAccountError.value = null

        viewModelScope.launch {
            when (val result = authRepository.deleteCurrentAccount()) {
                DeleteAccountResult.Success -> Unit
                DeleteAccountResult.RequiresRecentLogin -> {
                    _deleteAccountError.value =
                        "For security reasons, please log out and log back in before deleting your account."
                }
                DeleteAccountResult.NotSignedIn -> {
                    _deleteAccountError.value = "No user is currently signed in."
                }
                is DeleteAccountResult.Failed -> {
                    _deleteAccountError.value = result.message
                }
            }
            _isDeletingAccount.value = false
        }
    }
}
