package com.example.luma.ui.map

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.luma.data.local.LatLng
import com.example.luma.data.local.Place
import com.example.luma.data.local.Route
import com.example.luma.data.local.UserLocation
import com.example.luma.data.local.walk.WalkService
import com.example.luma.ui.app.LumaAppPreviewScaffold
import com.example.luma.ui.components.LumaDockedSearchBar
import com.example.luma.ui.theme.LumaTheme
import com.example.luma.utils.toBoundingBox
import com.example.luma.utils.toGeoJson
import com.example.luma.utils.toPointGeoJson
import org.maplibre.compose.camera.CameraFit
import org.maplibre.compose.camera.CameraUpdate
import org.maplibre.compose.expressions.dsl.const
import org.maplibre.compose.layers.CircleLayer
import org.maplibre.compose.layers.LineLayer
import org.maplibre.compose.map.MapState
import org.maplibre.compose.map.MaplibreMap
import org.maplibre.compose.map.rememberMapState
import org.maplibre.compose.overlay.CompassButton
import org.maplibre.compose.overlay.ExpandingAttributionButton
import org.maplibre.compose.overlay.MaplibreLogo
import org.maplibre.compose.overlay.ScaleBar
import org.maplibre.compose.overlay.ZoomButtons
import org.maplibre.compose.sources.GeoJsonData
import org.maplibre.compose.sources.rememberGeoJsonSource
import org.maplibre.compose.style.BaseStyle
import org.maplibre.compose.util.DpPadding
import org.maplibre.spatialk.geojson.Position
import java.time.LocalTime
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.style.TextAlign
import com.example.luma.data.local.guardian.Guardian


@Composable
fun MapScreen(mapViewModel: MapViewModel){

    val state by mapViewModel.state.collectAsStateWithLifecycle()
    val userLocation by mapViewModel.userLocation.collectAsStateWithLifecycle()
    val guardians by mapViewModel.guardians.collectAsStateWithLifecycle()

    val context = LocalContext.current

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* nothing to do: the service works either way */ }

    fun requestNotificationsIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = results.values.any { it }      // fine OR coarse is enough
        mapViewModel.onLocationPermissionResult(granted)

        requestNotificationsIfNeeded()
    }


    LaunchedEffect(Unit) {
        val permissions = arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        val alreadyGranted = permissions.any {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
        if (alreadyGranted) {
            mapViewModel.onLocationPermissionResult(true)

            requestNotificationsIfNeeded()
        }
        else permissionLauncher.launch(permissions)
    }

    LaunchedEffect(state is MapUiState.WalkInProgress) {
        if(state is MapUiState.WalkInProgress){
            ContextCompat.startForegroundService(context, Intent(context, WalkService::class.java))
        }
    }

    MapContent(
        state,
        userLocation,
        guardians,
        mapViewModel::onQueryChange,
        mapViewModel::onMatchSelected,
        mapViewModel::onDestinationConfirmed,
        mapViewModel::onRequestConfirmation,
        mapViewModel::onDismissConfirmation,
        mapViewModel::onSosSent,
        mapViewModel::onWalkCanceled,
        mapViewModel::onWalkFinished)
}

@Composable
fun MapContent(
    state: MapUiState,
    userLocation: UserLocation?,
    guardians: List<Guardian>,
    onQueryChange: (String) -> Unit,
    onMatchSelected: (Place) -> Unit,
    onDestinationConfirmed: (List<Guardian>) -> Unit,
    onRequestConfirmation: (WalkConfirmationDialogType) -> Unit,
    onDismissConfirmation: () -> Unit,
    onSosSent: () -> Unit,
    onWalkCanceled: () -> Unit,
    onWalkFinished: () -> Unit
){
    val mapLibreState =
        rememberMapState(baseStyle = BaseStyle.Uri("https://tiles.openfreemap.org/styles/liberty")
        ){
            // Route layer
            val routeSource = rememberGeoJsonSource(
                GeoJsonData.JsonString(state.routeOrNull().toGeoJson())
            )

            LineLayer(id = "route", source = routeSource,
                width = const(4.dp), color = const(MaterialTheme.colorScheme.primary))

            // destination pin

            val destinationSource = rememberGeoJsonSource(
                GeoJsonData.JsonString(state.destinationOrNull()?.latLng.toPointGeoJson())
            )

            CircleLayer(id = "destination-dot-outline", source = destinationSource,
                radius = const(10.dp), color = const(MaterialTheme.colorScheme.background))
            CircleLayer(id = "destination-dot", source = destinationSource,
                radius = const(7.dp), color = const(MaterialTheme.colorScheme.tertiary))


            // user location dots
            val userSource = rememberGeoJsonSource(
                GeoJsonData.JsonString(userLocation.toGeoJson())
            )
            CircleLayer(id = "user-dot-outline", source = userSource,
                radius = const(10.dp), color = const(MaterialTheme.colorScheme.background))
            CircleLayer(id = "user-dot", source = userSource,
                radius = const(7.dp), color = const(MaterialTheme.colorScheme.primary))
        }

    val route = state.routeOrNull()
    val hasLocation = userLocation != null

    LaunchedEffect(mapLibreState, route, hasLocation) {
        if (route != null && route.points.size >= 2) {
            mapLibreState.animateCameraToBounds(
                boundingBox = route.toBoundingBox(),
                fit = CameraFit(
                    fitPadding = DpPadding(
                        left = 32.dp,
                        top = 120.dp,
                        right = 32.dp,
                        bottom = 220.dp
                    )
                )
            )
        }
        else {
            userLocation?.let { userLocation ->
                mapLibreState.animateCamera(
                    update = CameraUpdate(
                        center = Position(latitude = userLocation.latLng.latitude, longitude = userLocation.latLng.longitude),
                        zoom = 15.0
                    )
                )
            }
        }
    }

    var showSelectGuardiansDialog by rememberSaveable { mutableStateOf(false) }

    MaplibreMap(state = mapLibreState,  modifier = Modifier
        .fillMaxWidth()
        .fillMaxHeight(),
    ){
        when(state){
            is MapUiState.SelectingDestination -> {
                DestinationSelection(
                    state,
                    mapLibreState,
                    onQueryChange,
                    onMatchSelected,
                    { showSelectGuardiansDialog = true})
            }
            is MapUiState.WalkInProgress -> {
                CurrentWalk(
                    state,
                    onRequestConfirmation,
                    onDismissConfirmation,
                    onSosSent,
                    onWalkCanceled,
                    onWalkFinished
                )
            }
        }
    }

    if (showSelectGuardiansDialog){
        SelectGuardiansDialog(
            guardians = guardians,
            onDismiss = {
                showSelectGuardiansDialog = false
            },
            onConfirm = { guardians ->
                showSelectGuardiansDialog = false
                onDestinationConfirmed(guardians)
            }
        )
    }
}

@Composable
fun DestinationSelection(
    state: MapUiState.SelectingDestination,
    mapLibreState: MapState,
    onQueryChange: (String) -> Unit,
    onMatchSelected: (Place) -> Unit,
    onDestinationConfirmed: () -> Unit
){

    Column(modifier = Modifier
        .fillMaxWidth()
        .fillMaxHeight()
        .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        LumaDockedSearchBar(state.query, state.matches, onQueryChange, onMatchSelected)

        Column(modifier = Modifier
            .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(modifier = Modifier
                .fillMaxWidth()
                .height(300.dp),
            ) {

                ScaleBar(
                    metersPerDp = { mapLibreState.viewport?.metersPerDpAtCenter ?: 0.0 }, // (1)!
                    modifier = Modifier.align(Alignment.BottomEnd),
                )
                CompassButton(modifier = Modifier.align(Alignment.TopEnd))
                ZoomButtons(Modifier.align(Alignment.CenterEnd))
                MaplibreLogo(Modifier.align(Alignment.BottomStart))
                ExpandingAttributionButton(
                    modifier = Modifier.align(Alignment.BottomEnd),
                    contentAlignment = Alignment.BottomEnd,
                )
            }
            val readyRoute = state.readyRoute
            if (readyRoute != null){
                Card(modifier = Modifier
                    .fillMaxWidth(),
                ) {

                    Column(modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {

                        val inKm = readyRoute.distanceMeters >= 1000
                        val distanceString =
                            if (inKm) "${String.format(LocalLocale.current.platformLocale,"%.1f", readyRoute.distanceMeters / 1000)} km"
                            else "${readyRoute.distanceMeters} m"

                        Text(
                            text = "Distance: $distanceString",
                            fontWeight = FontWeight.Black
                        )

                        val arrivalTime = LocalTime.now().plusSeconds(readyRoute.durationSeconds.toLong())
                        Text(
                            text = "Arriving at: ${arrivalTime.hour}:${arrivalTime.minute}",
                            fontWeight = FontWeight.Black
                        )

                        Button(
                            { onDestinationConfirmed() },
                            enabled = state.canConfirm
                        ){
                            Text("Confirm")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SelectGuardiansDialog(
    guardians: List<Guardian>,
    onDismiss: () -> Unit,
    onConfirm: (List<Guardian>) -> Unit
){

    var selectedGuardians by rememberSaveable { mutableStateOf(emptyList<Guardian>()) }

    AlertDialog(
        onDismissRequest = { onDismiss() },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(selectedGuardians) }
            ) {
                Text("Start walk!")
            }
        },
        dismissButton = {
            TextButton(onClick = { onDismiss() }) {
                Text("Cancel")
            }
        },
        title = {
            Text(
                text = "Choose your guardians for this walk",
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            LazyColumn(modifier = Modifier
            ) {
                items(guardians){ guardian ->

                    Card(modifier = Modifier
                        .padding(16.dp)
                        .fillMaxWidth()
                    ) {
                        Row(modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = guardian.fullName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )

                            IconButton(onClick = {
                                if (selectedGuardians.contains(guardian)){
                                    selectedGuardians -= guardian
                                }else{
                                    selectedGuardians += guardian
                                }
                            }) {
                                Icon(
                                    imageVector = if(selectedGuardians.contains(guardian)) Icons.Default.Clear else Icons.Default.Add,
                                    contentDescription = "${if(selectedGuardians.contains(guardian)) "Select" else "Unselect"} guardian for this walk.")
                            }
                        }
                    }
                }
            }
        }
    )
}

@Composable
fun CurrentWalk(
    state: MapUiState.WalkInProgress,
    onRequestConfirmation: (WalkConfirmationDialogType) -> Unit,
    onDismissConfirmation: () -> Unit,
    onSosSent: () -> Unit,
    onWalkCanceled: () -> Unit,
    onWalkFinished: () -> Unit
){

    Column(modifier = Modifier
        .fillMaxWidth()
        .fillMaxHeight()
        .padding(16.dp),
        verticalArrangement = Arrangement.Bottom,
        horizontalAlignment = Alignment.CenterHorizontally) {

        // Directions

        // Buttons
        Column(modifier = Modifier
            .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier
                .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton({ onRequestConfirmation(WalkConfirmationDialogType.Cancel) }, modifier = Modifier
                    .weight(1.0f)) {
                    Text("Cancel")
                }
                FilledTonalButton({ onRequestConfirmation(WalkConfirmationDialogType.Finish) }, modifier = Modifier
                    .weight(1.0f)) {
                    Text("Finish")
                }
            }

            Row(modifier = Modifier
                .height(150.dp)
                .fillMaxWidth(),
                horizontalArrangement = Arrangement.Center) {
                Button({ onSosSent() }, modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("SOS")
                }
            }
        }

    }

    if(state.walkConfirmationDialogType == WalkConfirmationDialogType.Cancel){
        CurrentWalkAlertDialog(
            title = "Do you want to cancel ?",
            onDismiss = { onDismissConfirmation() },
            onConfirm = {
                onDismissConfirmation()
                onWalkCanceled()
            }
        )
    }

    if(state.walkConfirmationDialogType == WalkConfirmationDialogType.Finish){
        CurrentWalkAlertDialog(
            title = "Did you arrive at destination ?",
            onDismiss = { onDismissConfirmation() },
            onConfirm = {
                onDismissConfirmation()
                onWalkFinished()
            }
        )
    }
}


@Composable
fun CurrentWalkAlertDialog(
    title: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
){
    AlertDialog(
        onDismissRequest = { onDismiss() },
        title = { Text(title) },
        confirmButton = {
            TextButton(onClick = { onConfirm() }) {
                Text("Confirm")
            }
        },
        dismissButton = {
            TextButton(onClick = { onDismiss() }) {
                Text("Cancel")
            }
        },

    )
}

@Preview
@Composable
fun MapScreenPreview(){
    LumaTheme() {
        LumaAppPreviewScaffold {
            MapContent(
                MapUiState.SelectingDestination("", listOf(Place("Home", LatLng(0.0, 0.0)), Place("Gym",
                    LatLng(0.0 ,0.0)))),
                UserLocation(LatLng(0.0,0.0), 0.0f),
                emptyList(),
                {},
                {},
                {},
                {},
                {},
                {},
                {},
                {})
        }
    }
}

