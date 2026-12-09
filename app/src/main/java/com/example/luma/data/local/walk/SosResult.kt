package com.example.luma.data.local.walk

sealed interface SendSosResult {
    data object Success : SendSosResult
    data object AlreadySent : SendSosResult
    data object NoActiveWalk : SendSosResult
    data object Failed : SendSosResult
}

sealed interface CancelSosResult {
    data object Success : CancelSosResult
    data object SosNotActive : CancelSosResult
    data object NoActiveWalk : CancelSosResult
    data object Failed : CancelSosResult
}