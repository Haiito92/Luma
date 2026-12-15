package com.example.luma.ui.map

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Straight
import androidx.compose.material.icons.filled.TurnLeft
import androidx.compose.material.icons.filled.TurnRight
import androidx.compose.material.icons.filled.TurnSharpLeft
import androidx.compose.material.icons.filled.TurnSharpRight
import androidx.compose.material.icons.filled.TurnSlightLeft
import androidx.compose.material.icons.filled.TurnSlightRight
import androidx.compose.material.icons.filled.UTurnLeft
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.luma.data.local.map.Place
import com.example.luma.data.local.location.LatLng
import com.example.luma.data.local.location.UserLocation
import com.example.luma.data.local.walk.WalkService
import com.example.luma.ui.app.LumaAppPreviewScaffold
import com.example.luma.ui.theme.LumaTheme
import com.example.luma.data.local.map.route.RouteStep
import com.example.luma.data.local.guardian.Guardian
import com.example.luma.data.local.guardian.GuardiansResult
import com.example.luma.data.local.guardian.InvitationAlert
import com.example.luma.ui.map.components.ActiveWalkContent
import com.example.luma.ui.map.components.LumaMap
import com.example.luma.ui.map.components.PlanningWalkContent


@Composable
fun MapScreen(
    mapViewModel: MapViewModel,
    onOpenGuardians: () -> Unit = {},
    bottomOverlayPadding: Dp = 0.dp
){

    val state by mapViewModel.state.collectAsStateWithLifecycle()
    val userLocation by mapViewModel.userLocation.collectAsStateWithLifecycle()
    val cameraCenterTrigger by mapViewModel.cameraCenterTrigger.collectAsStateWithLifecycle()
    val heading by mapViewModel.heading.collectAsStateWithLifecycle()
    val guardiansResult by mapViewModel.guardiansResult.collectAsStateWithLifecycle()
    val invitationAlert by mapViewModel.invitationAlert.collectAsStateWithLifecycle()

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

    val isWalkInProgress = state is MapUiState.WalkInProgress
    LaunchedEffect(isWalkInProgress) {
        if(isWalkInProgress){
            ContextCompat.startForegroundService(context, Intent(context, WalkService::class.java))

            mapViewModel.startHeadingUpdates()
        }
        else{
            mapViewModel.stopHeadingUpdates()

        }
    }

    MapContent(
        state,
        userLocation,
        heading,
        guardiansResult,
        mapViewModel::onQueryChange,
        mapViewModel::onMatchSelected,
        mapViewModel::onDestinationConfirmed,
        mapViewModel::onRequestConfirmation,
        mapViewModel::onDismissConfirmation,
        mapViewModel::onSosSent,
        mapViewModel::onSosCancel,
        mapViewModel::onWalkCanceled,
        mapViewModel::onWalkFinished,
        invitationAlert,
        mapViewModel::onDismissInvitationAlert,
        onOpenGuardians,
        mapViewModel::onRouteAlternativeSelected,
        bottomOverlayPadding,
        cameraCenterTrigger)
}

@Composable
fun MapContent(
    state: MapUiState,
    userLocation: UserLocation?,
    heading: Float?,
    guardiansResult: GuardiansResult,
    onQueryChange: (String) -> Unit,
    onMatchSelected: (Place) -> Unit,
    onDestinationConfirmed: (List<Guardian>) -> Unit,
    onRequestConfirmation: (WalkConfirmationDialogType) -> Unit,
    onDismissConfirmation: () -> Unit,
    onSosSent: () -> Unit,
    onSosCancel: () -> Unit,
    onWalkCanceled: () -> Unit,
    onWalkFinished: () -> Unit,
    invitationAlert: InvitationAlert? = null,
    onDismissInvitationAlert: () -> Unit = {},
    onOpenGuardians: () -> Unit = {},
    onSelectRouteAlternative: (Int) -> Unit = {},
    bottomOverlayPadding: Dp = 0.dp,
    cameraCenterTrigger: Int = 0
){
    Box(modifier = Modifier.fillMaxSize()) {
        LumaMap(
            route = state.routeOrNull(),
            walkInProgress = state is MapUiState.WalkInProgress,
            userLocation = userLocation,
            heading = heading,
            alternativeRoutes = state.alternativeRoutes(),
            routeLighting = state.selectedRouteLightingOrNull(),
            cameraCenterTrigger = cameraCenterTrigger
        ) { mapState ->

            AnimatedContent(
                targetState = state,
                contentKey = {
                    when (it) {
                        is MapUiState.SelectingDestination -> "planning"
                        is MapUiState.WalkInProgress -> "active"
                    }
                },
            ) { targetState ->
                when (targetState) {
                    is MapUiState.SelectingDestination -> {
                        PlanningWalkContent(
                            targetState,
                            mapState,
                            guardiansResult,
                            onQueryChange,
                            onMatchSelected,
                            onDestinationConfirmed,
                            onSelectRouteAlternative,
                            bottomOverlayPadding
                        )
                    }
                    is MapUiState.WalkInProgress -> {
                        ActiveWalkContent(
                            targetState,
                            onRequestConfirmation,
                            onDismissConfirmation,
                            onSosSent,
                            onSosCancel,
                            onWalkCanceled,
                            onWalkFinished,
                            bottomOverlayPadding
                        )
                    }
                }
            }
        }

        if (invitationAlert != null) {
            InvitationBannerCard(
                alert = invitationAlert,
                onView = {
                    onDismissInvitationAlert()
                    onOpenGuardians()
                },
                onDismiss = onDismissInvitationAlert,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 76.dp, start = 16.dp, end = 16.dp)
            )
        }
    }
}

@Composable
private fun InvitationBannerCard(
    alert: InvitationAlert,
    onView: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Notifications,
                contentDescription = alert.invitationType,
                tint = MaterialTheme.colorScheme.primary
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = alert.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = alert.message,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            TextButton(onClick = onView) {
                Text("View")
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Dismiss"
                )
            }
        }
    }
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
                0.0f,
                GuardiansResult.NotSignIn,
                {},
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