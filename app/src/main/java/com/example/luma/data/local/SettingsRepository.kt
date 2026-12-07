package com.example.luma.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class ColorBlindnessMode(val label: String) {
    None("None"),
    Protanopia("Protanopia"),
    Deuteranopia("Deuteranopia"),
    Tritanopia("Tritanopia");

    companion object {
        fun fromLabel(label: String?): ColorBlindnessMode =
            entries.firstOrNull { it.label == label } ?: None
    }
}

class SettingsRepository(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _shareLocation = MutableStateFlow(prefs.getBoolean(KEY_SHARE_LOCATION, true))
    val shareLocation: StateFlow<Boolean> = _shareLocation.asStateFlow()

    private val _nightMode = MutableStateFlow(prefs.getBoolean(KEY_NIGHT_MODE, false))
    val nightMode: StateFlow<Boolean> = _nightMode.asStateFlow()

    val colorBlindnessOptions: List<String> = ColorBlindnessMode.entries.map { it.label }

    private val _selectedColorBlindness = MutableStateFlow(
        ColorBlindnessMode.fromLabel(prefs.getString(KEY_COLOR_BLINDNESS, null)).label
    )
    val selectedColorBlindness: StateFlow<String> = _selectedColorBlindness.asStateFlow()

    fun setShareLocation(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHARE_LOCATION, enabled).apply()
        _shareLocation.update { enabled }
    }

    fun setNightMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_NIGHT_MODE, enabled).apply()
        _nightMode.update { enabled }
    }

    fun setColorBlindness(option: String) {
        val normalized = ColorBlindnessMode.fromLabel(option).label
        prefs.edit().putString(KEY_COLOR_BLINDNESS, normalized).apply()
        _selectedColorBlindness.update { normalized }
    }

    private companion object {
        const val PREFS_NAME = "luma_settings"
        const val KEY_SHARE_LOCATION = "share_location"
        const val KEY_NIGHT_MODE = "night_mode"
        const val KEY_COLOR_BLINDNESS = "color_blindness"
    }
}
