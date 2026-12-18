package com.example.luma.utils

import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

fun formatDuration(seconds: Double): String {
    val totalMinutes = (seconds / 60).toInt()
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60

    return when {
        hours > 0 -> "${hours}h ${minutes}min"
        else -> "$minutes min"
    }
}

fun formatDistance(distance: Double): String {
    val inKm = distance >= 1000

    return if (inKm) {
        "${String.format(Locale.getDefault(), "%.1f", distance / 1000)} km"
    } else {
        "${distance.roundToInt()} m"
    }
}

fun formatTime(time: LocalTime) : String {
    return time.format(DateTimeFormatter.ofPattern("HH:mm"))
}