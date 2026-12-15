package com.example.luma.data.local.map

import com.example.luma.data.local.map.route.RouteLighting

sealed interface LightingResult {
    data object Loading : LightingResult
    data class Available(
        val lighting: RouteLighting
    ) : LightingResult
    data object Unavailable : LightingResult
}