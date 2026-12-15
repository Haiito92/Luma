package com.example.luma.data.local.auth

data class LumaUser(
    val documentId: String = "",
    val id: Long = 0L,
    val name: String = "",
    val lastName: String = "",
    val email: String = "",
    val photoBase64: String = "",
)
