package com.example.luma.ui.map.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Sos
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.luma.data.local.map.route.RouteStep
import com.example.luma.ui.map.MapUiState
import com.example.luma.ui.map.WalkConfirmationDialogType
import com.example.luma.ui.map.getManeuverIcon
import com.example.luma.ui.map.getManeuverText
import com.example.luma.utils.formatDistance
import com.example.luma.utils.formatTime
import java.time.LocalTime

@Composable
fun ActiveWalkContent(
    state: MapUiState.WalkInProgress,
    onRequestConfirmation: (WalkConfirmationDialogType) -> Unit,
    onDismissConfirmation: () -> Unit,
    onSosSent: () -> Unit,
    onSosCanceled: () -> Unit,
    onWalkCanceled: () -> Unit,
    onWalkFinished: () -> Unit,
    bottomOverlayPadding: Dp = 0.dp
) {
    val route =  state.walk.route

    Column(modifier = Modifier
        .fillMaxWidth()
        .fillMaxHeight()
        .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 16.dp + bottomOverlayPadding),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally) {

        DirectionCard(
            if (route.steps.isNotEmpty()) route.steps[0] else null,
            route.distanceMeters,
            route.durationSeconds
        )

        WalkButtons(
            state.walk.sosActive,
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

    if(state.walkConfirmationDialogType == WalkConfirmationDialogType.CancelSos){
        CurrentWalkAlertDialog(
            title = "Do you want to cancel the SOS ?",
            onDismiss = { onDismissConfirmation() },
            onConfirm = {
                onDismissConfirmation()
                onSosCanceled()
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
    sosActive: Boolean,
    onRequestConfirmation: (WalkConfirmationDialogType) -> Unit,
    onSosSent: () -> Unit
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
                onClick = {
                    if(!sosActive) onSosSent()
                    else onRequestConfirmation(WalkConfirmationDialogType.CancelSos)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if(!sosActive) colorScheme.error else ButtonDefaults.buttonColors().containerColor,
                    contentColor = if(!sosActive) colorScheme.onError else ButtonDefaults.buttonColors().contentColor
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
                        if(!sosActive) "Send an emergency alert"
                        else "Cancel your alert",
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

