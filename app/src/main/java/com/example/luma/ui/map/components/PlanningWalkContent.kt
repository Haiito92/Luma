package com.example.luma.ui.map.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.luma.data.local.map.Place
import com.example.luma.data.local.guardian.Guardian
import com.example.luma.data.local.guardian.GuardiansResult
import com.example.luma.data.local.map.route.RouteLighting
import com.example.luma.ui.components.LumaDockedSearchBar
import com.example.luma.ui.map.MapUiState
import com.example.luma.ui.map.RouteStatus
import com.example.luma.utils.formatDistance
import com.example.luma.utils.formatTime
import org.maplibre.compose.map.MapState
import org.maplibre.compose.overlay.CompassButton
import org.maplibre.compose.overlay.ExpandingAttributionButton
import org.maplibre.compose.overlay.MaplibreLogo
import org.maplibre.compose.overlay.ScaleBar
import org.maplibre.compose.overlay.ZoomButtons
import java.time.LocalTime
import kotlin.collections.minus
import kotlin.collections.plus
import kotlin.math.roundToInt

@Composable
fun PlanningWalkContent(
    state: MapUiState.SelectingDestination,
    mapLibreState: MapState,
    guardiansResult: GuardiansResult,
    onQueryChange: (String) -> Unit,
    onMatchSelected: (Place) -> Unit,
    onDestinationConfirmed: (List<Guardian>) -> Unit
) {

    var showSelectGuardiansDialog by rememberSaveable { mutableStateOf(false) }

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
                // ZoomButtons(Modifier.align(Alignment.CenterEnd))
                MaplibreLogo(Modifier.align(Alignment.BottomStart))
                ExpandingAttributionButton(
                    modifier = Modifier.align(Alignment.BottomEnd),
                    contentAlignment = Alignment.BottomEnd,
                )
            }
            val readyRoute = state.readyRoute
            val readyLighting = state.readyLighting
            if (readyRoute != null && readyLighting != null){
                DestinationConfirmationCard(
                    distanceMeters = readyRoute.distanceMeters,
                    durationSeconds = readyRoute.durationSeconds,
                    readyLighting,
                    canConfirm = state.canConfirm,
                    onConfirm = { showSelectGuardiansDialog = true }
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
fun DestinationConfirmationCard(
    distanceMeters: Double,
    durationSeconds: Double,
    lighting: RouteLighting,
    canConfirm: Boolean,
    onConfirm: () -> Unit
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Your journey",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        text = "Review your trip before starting",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant
            )

            // Journey information
            val distanceString = formatDistance(distanceMeters)

            val arrivalTime = LocalTime.now()
                .plusSeconds(durationSeconds.toLong())

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Distance
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Route,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )

                        Text(
                            text = "DISTANCE",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Text(
                        text = distanceString,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Estimated arrival
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )

                        Text(
                            text = "EST. ARRIVAL",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Text(
                        text = formatTime(arrivalTime),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant
            )

            RouteLightingSummary(
                lighting = lighting
            )

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant
            )

            // Confirmation button
            Button(
                onClick = onConfirm,
                enabled = canConfirm,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    text = "Choose guardians",
                    style = MaterialTheme.typography.titleMedium,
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
        verticalArrangement = Arrangement.spacedBy(8.dp)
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
            CompactLightingLegend("Lit", lighting.litPercentage, colors.tertiary)
            CompactLightingLegend("Unlit", lighting.unlitPercentage, colors.error)
            CompactLightingLegend("Unknown", lighting.unknownPercentage, colors.outline)
        }

        Text(
            text = "Based on available OpenStreetMap data. Unknown doesn't mean unlit.",
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant
        )
    }
}

@Composable
private fun CompactLightingLegend(
    label: String,
    percentage: Double,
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
            text = "$label ${percentage.roundToInt()}%",
            style = MaterialTheme.typography.labelSmall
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