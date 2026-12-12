package com.example.luma.data.local.walk

sealed interface WalksUpdateResult {
    data class Success(val walks: List<Walk>) : WalksUpdateResult
    data object NotSignedIn : WalksUpdateResult
    data object Failed : WalksUpdateResult
}