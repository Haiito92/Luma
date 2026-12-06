package com.example.luma.ui.map.components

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.luma.data.local.Place
import com.example.luma.data.local.guardian.Guardian
import com.example.luma.data.local.guardian.GuardiansResult
import com.example.luma.ui.components.LumaDockedSearchBar
import com.example.luma.ui.map.MapUiState
import com.example.luma.ui.map.formatTime
import org.maplibre.compose.map.MapState
import org.maplibre.compose.overlay.CompassButton
import org.maplibre.compose.overlay.ExpandingAttributionButton
import org.maplibre.compose.overlay.MaplibreLogo
import org.maplibre.compose.overlay.ScaleBar
import org.maplibre.compose.overlay.ZoomButtons
import java.time.LocalTime
import kotlin.collections.minus
import kotlin.collections.plus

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
                            { showSelectGuardiansDialog = true },
                            enabled = state.canConfirm
                        ){
                            Text("Confirm")
                        }
                    }
                }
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