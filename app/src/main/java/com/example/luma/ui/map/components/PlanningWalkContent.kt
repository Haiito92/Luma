package com.example.luma.ui.map.components


import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.luma.data.local.map.Place
import com.example.luma.data.local.guardian.Guardian
import com.example.luma.data.local.guardian.GuardiansResult
import com.example.luma.data.local.map.LightingResult
import com.example.luma.data.local.map.route.RouteLighting
import com.example.luma.data.local.map.route.RouteWithLighting
import com.example.luma.ui.components.LumaDockedSearchBar
import com.example.luma.ui.map.MapUiState
import com.example.luma.ui.map.RouteStatus
import com.example.luma.ui.map.findRecommendedLitRouteIndex
import com.example.luma.utils.formatDistance
import com.example.luma.utils.formatTime
import org.maplibre.compose.map.MapState
import org.maplibre.compose.overlay.CompassButton
import org.maplibre.compose.overlay.ExpandingAttributionButton
import org.maplibre.compose.overlay.MaplibreLogo
import org.maplibre.compose.overlay.ScaleBar
import java.time.LocalTime
import kotlin.collections.minus
import kotlin.collections.plus
import kotlin.math.roundToInt
import androidx.compose.ui.platform.LocalLocale

@Composable
fun PlanningWalkContent(
    state: MapUiState.SelectingDestination,
    mapLibreState: MapState,
    guardiansResult: GuardiansResult,
    onQueryChange: (String) -> Unit,
    onMatchSelected: (Place) -> Unit,
    onDestinationConfirmed: (List<Guardian>) -> Unit,
    onSelectRouteAlternative: (Int) -> Unit = {},
    bottomOverlayPadding: Dp = 0.dp
) {

    var showSelectGuardiansDialog by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .padding(start = 8.dp, top = 8.dp, end = 8.dp, bottom = 8.dp + bottomOverlayPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LumaDockedSearchBar(
            query = state.query,
            matches = state.matches,
            onQueryChange = onQueryChange,
            onMatchSelected = onMatchSelected,
            modifier = Modifier.fillMaxWidth()
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            ScaleBar(
                metersPerDp = { mapLibreState.viewport?.metersPerDpAtCenter ?: 0.0 },
                modifier = Modifier.align(Alignment.BottomEnd),
            )
            CompassButton(modifier = Modifier.align(Alignment.TopEnd))
            MaplibreLogo(Modifier.align(Alignment.BottomStart))
            ExpandingAttributionButton(
                modifier = Modifier.align(Alignment.BottomEnd),
                contentAlignment = Alignment.BottomEnd,
            )
        }

        val readyStatus = state.routeStatus as? RouteStatus.Ready
        val readyRoute = state.readyRoute
        if (readyRoute != null && readyStatus != null) {
            DestinationConfirmationCard(
                distanceMeters = readyRoute.distanceMeters,
                durationSeconds = readyRoute.durationSeconds,
                lightingResult = state.lightingResult,
                canConfirm = state.canConfirm,
                onConfirm = { showSelectGuardiansDialog = true },
                routes = readyStatus.routes,
                selectedRouteIndex = readyStatus.selectedRouteIndex,
                onSelectRouteAlternative = onSelectRouteAlternative
            )
        } else if (state.selectedDestination != null) {
            RouteStatusCard(state.routeStatus)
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
private fun RouteStatusCard(routeStatus: RouteStatus) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (routeStatus == RouteStatus.Loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp
                )
            }
            val message = when (routeStatus) {
                RouteStatus.Loading -> "Calculating walking routes..."
                RouteStatus.NoRoute -> "No walking route found for this destination."
                RouteStatus.NoConnection -> "No internet connection. Check your network."
                RouteStatus.NoLocation -> "Waiting for your GPS location..."
                RouteStatus.Failed -> "Routing service busy. Please select the destination again."
                else -> ""
            }
            if (message.isNotEmpty()) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (routeStatus == RouteStatus.Failed || routeStatus == RouteStatus.NoConnection || routeStatus == RouteStatus.NoRoute) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
    }
}

@Composable
fun DestinationConfirmationCard(
    distanceMeters: Double,
    durationSeconds: Double,
    lightingResult: LightingResult,
    canConfirm: Boolean,
    onConfirm: () -> Unit,
    routes: List<RouteWithLighting> = emptyList(),
    selectedRouteIndex: Int = 0,
    onSelectRouteAlternative: (Int) -> Unit = {}
){
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 3.dp
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Your journey",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        text = "Review your trip before starting",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (routes.size == 1) {
                Text(
                    text = if (distanceMeters < 400.0) {
                        "Trip is too short for multiple route options."
                    } else {
                        "Only one practical walking route found for this trip."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (routes.size > 1) {
                val fastestIndex = routes.indices.minByOrNull {
                    routes[it].route.durationSeconds
                } ?: 0

                val recommendedLitIndex = routes.indices
                    .filter { index ->
                        val lighting = routes[index].lightingResult as? LightingResult.Available
                        lighting != null &&
                                (lighting.lighting.litDistanceMeters > 0.0 ||
                                        lighting.lighting.unlitDistanceMeters > 0.0)
                    }
                    .maxByOrNull { index ->
                        (routes[index].lightingResult as LightingResult.Available)
                            .lighting.litPercentage
                    }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    routes.forEachIndexed { index, option ->
                        val minutes = (option.route.durationSeconds / 60.0).roundToInt().coerceAtLeast(1)
                        val distanceLabel = formatDistance(option.route.distanceMeters)
                        val title = when {
                            index == fastestIndex -> "Fastest"
                            index == recommendedLitIndex -> "Best lit"
                            else -> "Option ${index + 1}"
                        }
                        val lightingDetail = when (val lr = option.lightingResult) {
                            is LightingResult.Loading -> "Checking light..."
                            is LightingResult.Unavailable -> "Light N/A"
                            is LightingResult.Available -> {
                                val lighting = lr.lighting
                                if (lighting.litDistanceMeters > 0.0 || lighting.unlitDistanceMeters > 0.0) {
                                    "${"%.1f".format(LocalLocale.current.platformLocale, lighting.litPercentage)}% lit · ${"%.1f".format(LocalLocale.current.platformLocale, lighting.unlitPercentage)}% unlit"
                                } else {
                                    "100% unknown"
                                }
                            }
                        }
                        val isSelected = index == selectedRouteIndex
                        val optionBg = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        }
                        val optionContentColor = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                        val optionBorder = if (isSelected) {
                            null
                        } else {
                            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        }

                        Surface(
                            onClick = { onSelectRouteAlternative(index) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            color = optionBg,
                            contentColor = optionContentColor,
                            border = optionBorder
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$minutes min · $distanceLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = lightingDetail,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val availableLighting = (option.lightingResult as? LightingResult.Available)?.lighting
                                if (availableLighting != null) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(2.dp)),
                                        horizontalArrangement = Arrangement.spacedBy(1.dp)
                                    ) {
                                        if (availableLighting.litPercentage > 0.0) {
                                            Box(
                                                Modifier
                                                    .weight(availableLighting.litPercentage.toFloat())
                                                    .fillMaxHeight()
                                                    .background(MaterialTheme.colorScheme.tertiary)
                                            )
                                        }
                                        if (availableLighting.unlitPercentage > 0.0) {
                                            Box(
                                                Modifier
                                                    .weight(availableLighting.unlitPercentage.toFloat())
                                                    .fillMaxHeight()
                                                    .background(MaterialTheme.colorScheme.error)
                                            )
                                        }
                                        if (availableLighting.unknownPercentage > 0.0) {
                                            Box(
                                                Modifier
                                                    .weight(availableLighting.unknownPercentage.toFloat())
                                                    .fillMaxHeight()
                                                    .background(
                                                        if (isSelected) {
                                                            MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.45f)
                                                        } else {
                                                            MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                                                        }
                                                    )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant
            )

            val distanceString = formatDistance(distanceMeters)

            val arrivalTime = LocalTime.now()
                .plusSeconds(durationSeconds.toLong())

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Route,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )

                        Text(
                            text = "DISTANCE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Text(
                        text = distanceString,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )

                        Text(
                            text = "EST. ARRIVAL",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Text(
                        text = formatTime(arrivalTime),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant
            )

            when (lightingResult) {
                is LightingResult.Loading -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = "Loading street lighting...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                is LightingResult.Available -> {
                    RouteLightingSummary(
                        lighting = lightingResult.lighting
                    )
                }

                LightingResult.Unavailable -> {
                    Text(
                        text = "Lighting information is currently unavailable.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant
            )

            Button(
                onClick = onConfirm,
                enabled = canConfirm,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    text = "Choose guardians",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(Modifier.width(8.dp))

                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null
                )
            }
        }
    }
}

@Composable
fun RouteLightingSummary(
    lighting: RouteLighting,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "Street lighting",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (lighting.litPercentage > 0) {
                Box(
                    Modifier
                        .weight(lighting.litPercentage.toFloat())
                        .fillMaxHeight()
                        .background(colors.tertiary)
                )
            }

            if (lighting.unlitPercentage > 0) {
                Box(
                    Modifier
                        .weight(lighting.unlitPercentage.toFloat())
                        .fillMaxHeight()
                        .background(colors.error)
                )
            }

            if (lighting.unknownPercentage > 0) {
                Box(
                    Modifier
                        .weight(lighting.unknownPercentage.toFloat())
                        .fillMaxHeight()
                        .background(colors.outline)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            CompactLightingLegend(
                label = "Lit",
                percentage = lighting.litPercentage,
                distanceMeters = lighting.litDistanceMeters,
                color = colors.tertiary
            )
            CompactLightingLegend(
                label = "Unlit",
                percentage = lighting.unlitPercentage,
                distanceMeters = lighting.unlitDistanceMeters,
                color = colors.error
            )
            CompactLightingLegend(
                label = "Unknown",
                percentage = lighting.unknownPercentage,
                distanceMeters = lighting.unknownDistanceMeters,
                color = colors.outline
            )
        }

        Text(
            text = "Based on OpenStreetMap data. Unknown doesn't mean unlit.",
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant
        )
    }
}

@Composable
private fun CompactLightingLegend(
    label: String,
    percentage: Double,
    distanceMeters: Double,
    color: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            Modifier
                .size(7.dp)
                .background(color, CircleShape)
        )

        Text(
            text = "$label ${"%.1f".format(LocalLocale.current.platformLocale, percentage)}%",
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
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
