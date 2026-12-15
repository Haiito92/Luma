package com.example.luma.ui.guardians

data class GuardedUiItemState(
    val walkerId: String,
    val fullName: String,
    val linkId: String,
    val activeWalkId: String? = null,
    val isFavorite: Boolean = false,
    val hasActiveWalk: Boolean = false,
    val hasActiveSos: Boolean = false,
    val photoBase64: String = "",
)
