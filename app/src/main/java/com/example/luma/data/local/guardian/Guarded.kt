package com.example.luma.data.local.guardian

data class Guarded(
    val walkerId: String,
    val fullName: String,
    val linkId: String,
    val isFavorite: Boolean = false,
    val photoBase64: String = ""
)
