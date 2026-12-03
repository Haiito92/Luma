package com.example.luma

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.luma.data.LumaApplication
import com.example.luma.ui.app.LumaApp
import com.example.luma.ui.map.MapViewModel
import com.example.luma.ui.theme.LumaTheme

class MainActivity : ComponentActivity() {

    private val mapViewModel: MapViewModel by viewModels {
        viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as LumaApplication
                MapViewModel(app.container.mapRepository, app.container.locationRepository, app.container.walkRepository)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LumaTheme {
                LumaApp(mapViewModel = mapViewModel)
            }
        }
    }
}
