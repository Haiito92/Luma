package com.example.luma.ui.map

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.luma.data.LumaApplication

val MapViewModelFactory = viewModelFactory {
    initializer {
        val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as LumaApplication
        MapViewModel(
            app.container.mapRepository,
            app.container.locationRepository,
            app.container.walkRepository,
            app.container.guardiansRepository
        )
    }
}