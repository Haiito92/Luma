package com.example.luma.ui.profile

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.luma.data.local.auth.AuthRepository
import com.example.luma.data.local.auth.LumaUser
import com.example.luma.utils.encodeProfilePhotoUriToBase64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ProfileViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {
    val currentUser: StateFlow<LumaUser?> = authRepository.currentUser

    private val _isUpdatingPhoto = MutableStateFlow(false)
    val isUpdatingPhoto: StateFlow<Boolean> = _isUpdatingPhoto.asStateFlow()

    private val _photoError = MutableStateFlow<String?>(null)
    val photoError: StateFlow<String?> = _photoError.asStateFlow()

    fun onProfilePhotoSelected(context: Context, uri: Uri) {
        if (_isUpdatingPhoto.value) return
        _isUpdatingPhoto.value = true
        _photoError.value = null

        viewModelScope.launch {
            val encodedResult = encodeProfilePhotoUriToBase64(context, uri)
            val saveResult = encodedResult.fold(
                onSuccess = { encoded -> authRepository.updateProfilePhoto(encoded) },
                onFailure = { Result.failure(it) }
            )
            if (saveResult.isFailure) {
                _photoError.value = "Failed to update profile picture."
            }
            _isUpdatingPhoto.value = false
        }
    }

    fun onRemoveProfilePhoto() {
        if (_isUpdatingPhoto.value) return
        _isUpdatingPhoto.value = true
        _photoError.value = null

        viewModelScope.launch {
            val result = authRepository.updateProfilePhoto("")
            if (result.isFailure) {
                _photoError.value = "Failed to remove profile picture."
            }
            _isUpdatingPhoto.value = false
        }
    }
}
