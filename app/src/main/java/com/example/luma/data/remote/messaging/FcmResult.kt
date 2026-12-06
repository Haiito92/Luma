package com.example.luma.data.remote.messaging

sealed interface FcmResult {
    data object Success : FcmResult
    data object NotSignedIn : FcmResult
    data object Failed : FcmResult
}