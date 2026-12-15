package com.example.luma.data.local.guardian

data class Guardian(
    val fullName: String,
    val id: String,
    val linkId: String,
    val isFavorite: Boolean = false,
    val photoBase64: String = ""
)
