package com.example.luma.data.local.guardian

data class GuardianRequest(
    val linkId: String,
    val walkerFullName: String,
    val walkerEmail: String = "",
    val createdAtMillis: Long
)
