package com.example.luma

import android.content.Intent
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
import com.example.luma.data.local.walk.WalkService.Companion.WALK_ACTION_CANCEL_SOS
import com.example.luma.data.local.walk.WalkService.Companion.WALK_ACTION_CANCEL_WALK
import com.example.luma.data.local.walk.WalkService.Companion.WALK_ACTION_FINISH_WALK
import com.example.luma.ui.app.LumaApp
import com.example.luma.ui.map.MapViewModel
import com.example.luma.ui.map.WalkConfirmationDialogType
import com.example.luma.ui.theme.LumaTheme

class MainActivity : ComponentActivity() {

    private val mapViewModel: MapViewModel by viewModels {
        viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as LumaApplication
                MapViewModel(
                    app.container.mapRepository,
                    app.container.locationRepository,
                    app.container.headingRepository,
                    app.container.walkRepository,
                    app.container.guardiansRepository
                )
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        handleIntent(intent)

        setContent {
            LumaTheme {
                LumaApp(mapViewModel = mapViewModel)
            }
        }

    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?){
        when (intent?.action) {
            WALK_ACTION_CANCEL_WALK -> {
                mapViewModel.onRequestConfirmation(WalkConfirmationDialogType.Cancel)
            }

            WALK_ACTION_FINISH_WALK -> {
                mapViewModel.onRequestConfirmation(WalkConfirmationDialogType.Finish)
            }

            WALK_ACTION_CANCEL_SOS -> {
                mapViewModel.onRequestConfirmation(WalkConfirmationDialogType.CancelSos)
            }
        }
    }
}
