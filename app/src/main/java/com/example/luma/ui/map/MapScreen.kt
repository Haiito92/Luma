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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Sos
import androidx.compose.material.icons.filled.Straight
import androidx.compose.material.icons.filled.TurnLeft
import androidx.compose.material.icons.filled.TurnRight
import androidx.compose.material.icons.filled.TurnSharpLeft
import androidx.compose.material.icons.filled.TurnSharpRight
import androidx.compose.material.icons.filled.TurnSlightLeft
import androidx.compose.material.icons.filled.TurnSlightRight
import androidx.compose.material.icons.filled.UTurnLeft
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.luma.data.local.LatLng
import com.example.luma.data.local.Place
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import com.example.luma.data.local.RouteStep
import com.example.luma.data.local.guardian.Guardian
import com.example.luma.data.local.guardian.GuardiansResult
import java.time.format.DateTimeFormatter
import java.util.Locale


@Composable
fun MapScreen(mapViewModel: MapViewModel){

    val state by mapViewModel.state.collectAsStateWithLifecycle()
    val userLocation by mapViewModel.userLocation.collectAsStateWithLifecycle()
    val guardiansResult by mapViewModel.guardiansResult.collectAsStateWithLifecycle()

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
        // mapViewModel.onLocationPermissionResult(granted)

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
            // mapViewModel.onLocationPermissionResult(true)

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
        guardiansResult,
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
    guardiansResult: GuardiansResult,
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
            guardiansResult = guardiansResult,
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
                            text = "Arriving at: ${formatTime(arrivalTime)}",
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
    guardiansResult: GuardiansResult,
    onDismiss: () -> Unit,
    onConfirm: (List<Guardian>) -> Unit
){

    var selectedGuardians by rememberSaveable { mutableStateOf(emptyList<Guardian>()) }

    AlertDialog(
        onDismissRequest = { onDismiss() },
        confirmButton = {
            TextButton(
                enabled = guardiansResult is GuardiansResult.Success,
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

            when(guardiansResult){
                is GuardiansResult.Success -> {

                    val guardians = guardiansResult.guardians
                    if (guardians.isEmpty()){
                        Text(
                            text = "You don't have any guardian...",
                            style = MaterialTheme.typography.bodySmall,
                            fontStyle = FontStyle.Italic
                        )
                    }
                    else{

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
                }

                is GuardiansResult.Failed -> {
                    Text(
                        text = "Failed to query guardians!",
                        style = MaterialTheme.typography.bodySmall,
                        fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                is GuardiansResult.NotSignIn -> {
                    Text(
                        text = "Can't select guardians: not signed in!",
                        style = MaterialTheme.typography.bodySmall,
                        fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.error
                    )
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

    val route =  state.walk.route

    Column(modifier = Modifier
        .fillMaxWidth()
        .fillMaxHeight()
        .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally) {

        // Directions
        DirectionCard(
            if (route.steps.isNotEmpty()) route.steps[0] else null,
            route.distanceMeters,
            route.durationSeconds
        )

        // Buttons
        WalkButtons(
            onRequestConfirmation,
            onSosSent
        )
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
fun DirectionCard(
    step: RouteStep?,
    remainingDistanceMeters: Double,
    remainingDurationSeconds: Double
) {
    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (step != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Icon(
                        imageVector = getManeuverIcon(step),
                        contentDescription = null,
                        modifier = Modifier.size(40.dp)
                    )

                    Column {
                        Text(
                            text = getManeuverText(step),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )

                        if (step.streetName.isNotBlank()) {
                            Text(
                                text = "Onto ${step.streetName}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }


                Text(
                    text = formatDistance(step.distanceMeters),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
            } else {
                Text("No upcoming directions")
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Remaining distance")
                Text(formatDistance(remainingDistanceMeters))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Estimated arrival")

                val arrivalTime = LocalTime.now()
                    .plusSeconds(remainingDurationSeconds.toLong())

                Text(
                    text = formatTime(arrivalTime)
                )
            }
        }
    }
}

@Composable
fun WalkButtons(
    onRequestConfirmation: (WalkConfirmationDialogType) -> Unit,
    onSosSent: () -> Unit,
){
    val colorScheme = MaterialTheme.colorScheme

    Card(modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onRequestConfirmation(WalkConfirmationDialogType.Cancel)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Cancel")
                }

                Button(
                    onClick = {
                        onRequestConfirmation(WalkConfirmationDialogType.Finish)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Icon(Icons.Default.Check, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Finish")
                }
            }

            Button(
                onClick = onSosSent,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colorScheme.error,
                    contentColor = colorScheme.onError
                )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        Icons.Default.Sos,
                        contentDescription = null,
                        modifier = Modifier.size(32.dp)
                    )

                    Text(
                        "Send an emergency alert",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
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
                GuardiansResult.NotSignIn,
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

fun getManeuverIcon(step: RouteStep): ImageVector {
    return when (step.maneuverModifier) {
        "left" -> Icons.Default.TurnLeft
        "right" -> Icons.Default.TurnRight
        "slight left" -> Icons.Default.TurnSlightLeft
        "slight right" -> Icons.Default.TurnSlightRight
        "sharp left" -> Icons.Default.TurnSharpLeft
        "sharp right" -> Icons.Default.TurnSharpRight
        "uturn" -> Icons.Default.UTurnLeft
        else -> Icons.Default.Straight
    }
}

fun getManeuverText(step: RouteStep): String {
    return when (step.maneuverType) {
        "turn" -> when (step.maneuverModifier) {
            "left" -> "Turn left"
            "right" -> "Turn right"
            "slight left" -> "Turn slightly left"
            "slight right" -> "Turn slightly right"
            "sharp left" -> "Turn sharply left"
            "sharp right" -> "Turn sharply right"
            "uturn" -> "Make a U-turn"
            else -> "Turn"
        }

        "depart" -> "Start walking"
        "arrive" -> "You have arrived"
        "continue" -> "Continue straight"
        "new name" -> "Continue onto another street"
        "roundabout" -> "Enter the roundabout"
        "rotary" -> "Enter the rotary"
        "merge" -> "Merge"
        "fork" -> "Take the indicated fork"
        "end of road" -> "At the end of the road"
        else -> "Continue"
    }
}

fun formatDistance(distance: Double) : String {
    val inKm = distance >= 1000
    return if (inKm) "${String.format(Locale.getDefault(),"%.1f", distance / 1000)} km"
        else "${distance} m"
}

fun formatTime(time: LocalTime) : String {
    return time.format(DateTimeFormatter.ofPattern("HH:mm"))
}