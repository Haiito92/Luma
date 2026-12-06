package com.example.luma.ui.guardians

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.luma.R
import com.example.luma.data.local.guardian.Guardian
import com.example.luma.data.local.guardian.GuardianRequest
import com.example.luma.data.local.guardian.GuardiansResult
import com.example.luma.ui.app.LumaAppPreviewScaffold
import com.example.luma.ui.components.LumaTextField
import com.example.luma.ui.theme.LumaTheme
import kotlinx.coroutines.launch

@Composable
fun GuardiansScreen(
    onViewSos: (String) -> Unit,
    viewModel: GuardiansViewModel = viewModel(factory = GuardiansViewModelFactory)
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val guardiansResult by viewModel.guardiansResult.collectAsStateWithLifecycle()
    val guarded by viewModel.guarded.collectAsStateWithLifecycle()
    val pendingRequests by viewModel.pendingRequests.collectAsStateWithLifecycle()

    GuardiansContent(
        state = state,
        guardiansResult = guardiansResult,
        guardeds = guarded,
        pendingRequests = pendingRequests,
        onGuardiansTabClick = { viewModel.onTabSelected(GuardiansTab.Guardians) },
        onGuardedTabClick = { viewModel.onTabSelected(GuardiansTab.Guarded) },
        onOpenAddGuardian = viewModel::onOpenAddGuardian,
        onDismissAddGuardian = viewModel::onDismissAddGuardian,
        onAddGuardian = viewModel::onAddGuardian,
        onOpenPendingRequests = viewModel::onOpenPendingRequests,
        onDismissPendingRequests = viewModel::onDismissPendingRequests,
        onAcceptGuardianRequest = viewModel::onAcceptGuardianRequest,
        onDeclineGuardianRequest = viewModel::onDeclineGuardianRequest,
        onToggleFavorite = viewModel::onToggleFavorite,
        onRemoveContact = viewModel::onRemoveGuardian,
        onViewSos = onViewSos
    )
}

@Composable
fun GuardiansContent(
    state: GuardiansUiState = GuardiansUiState(),
    guardiansResult: GuardiansResult = GuardiansResult.NotSignIn,
    guardeds: List<GuardedUiItemState> = emptyList(),
    pendingRequests: List<GuardianRequest> = emptyList(),
    onGuardiansTabClick: () -> Unit = {},
    onGuardedTabClick: () -> Unit = {},
    onOpenAddGuardian: () -> Unit = {},
    onDismissAddGuardian: () -> Unit = {},
    onAddGuardian: (String) -> Unit = {},
    onOpenPendingRequests: () -> Unit = {},
    onDismissPendingRequests: () -> Unit = {},
    onAcceptGuardianRequest: (String) -> Unit = {},
    onDeclineGuardianRequest: (String) -> Unit = {},
    onToggleFavorite: (String) -> Unit = {},
    onRemoveContact: (String) -> Unit = {},
    onViewSos: (String) -> Unit = {}
) {
    var pendingDeleteLinkId by remember { mutableStateOf<String?>(null) }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            when (state.selectedTab) {
                GuardiansTab.Guardians -> {
                    GuardianFloatingActionButton(onOpenAddGuardian)
                }
                GuardiansTab.Guarded -> {
                    GuardedFloatingActionButton(
                        pendingCount = pendingRequests.size,
                        onViewPendingRequestClick = onOpenPendingRequests
                    )
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TabSelectorButton(
                    text = "Guardians",
                    selected = state.selectedTab == GuardiansTab.Guardians,
                    onClick = onGuardiansTabClick,
                    modifier = Modifier.weight(1f)
                )
                TabSelectorButton(
                    text = "Guarded",
                    selected = state.selectedTab == GuardiansTab.Guarded,
                    onClick = onGuardedTabClick,
                    modifier = Modifier.weight(1f)
                )
            }

            when (state.selectedTab) {
                GuardiansTab.Guardians -> {
                    GuardiansList(
                        guardiansResult = guardiansResult,
                        onToggleFavorite = onToggleFavorite,
                        onRequestDelete = { linkId -> pendingDeleteLinkId = linkId }
                    )
                }
                GuardiansTab.Guarded -> {
                    GuardedList(
                        guardeds = guardeds,
                        onToggleFavorite = onToggleFavorite,
                        onRequestDelete = { linkId -> pendingDeleteLinkId = linkId },
                        onViewSos = onViewSos
                    )
                }
            }
        }
    }

    if (state.isAddGuardianDialogOpen) {
        AddGuardianDialog(
            isAdding = state.isAddingGuardian,
            errorMessage = state.addGuardianError,
            onDismiss = onDismissAddGuardian,
            onConfirm = onAddGuardian
        )
    }

    if (state.isPendingRequestsDialogOpen) {
        PendingRequestsDialog(
            requests = pendingRequests,
            onAccept = onAcceptGuardianRequest,
            onDecline = onDeclineGuardianRequest,
            onDismiss = onDismissPendingRequests
        )
    }

    pendingDeleteLinkId?.let { linkId ->
        AlertDialog(
            onDismissRequest = { pendingDeleteLinkId = null },
            title = { Text("Remove Guardian") },
            text = { Text("Are you sure you want to remove this guardian?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRemoveContact(linkId)
                        pendingDeleteLinkId = null
                    }
                ) {
                    Text("Remove", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteLinkId = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun TabSelectorButton(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (selected) {
        Button(
            onClick = onClick,
            modifier = modifier,
            shape = RoundedCornerShape(16.dp)
        ) {
            Text(text = text, fontWeight = FontWeight.Bold)
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier,
            shape = RoundedCornerShape(16.dp)
        ) {
            Text(text = text)
        }
    }
}

@Composable
fun GuardianFloatingActionButton(
    onAddGuardiansClick: () -> Unit
) {
    FloatingActionButton(onClick = onAddGuardiansClick) {
        Icon(Icons.Default.Add, contentDescription = "Add Guardian")
    }
}

@Composable
fun GuardedFloatingActionButton(
    pendingCount: Int,
    onViewPendingRequestClick: () -> Unit
) {
    FloatingActionButton(onClick = onViewPendingRequestClick) {
        BadgedBox(
            badge = {
                if (pendingCount > 0) {
                    Badge {
                        Text(pendingCount.toString())
                    }
                }
            }
        ) {
            Icon(Icons.Default.Notifications, contentDescription = "View pending requests")
        }
    }
}

@Composable
fun GuardiansList(
    guardiansResult: GuardiansResult,
    onToggleFavorite: (String) -> Unit,
    onRequestDelete: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 80.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        when(guardiansResult){
            is GuardiansResult.Success -> {
                val guardians = guardiansResult.guardians
                items(guardians, key = { it.linkId }) { guardian ->
                    SwipeToDeleteGuardianCard(
                        name = guardian.fullName,
                        isFavorite = guardian.isFavorite,
                        onToggleFavorite = { onToggleFavorite(guardian.linkId) },
                        onRequestDelete = { onRequestDelete(guardian.linkId) }
                    )
                }
            }

            is GuardiansResult.Failed -> {
                item(){
                    Text(
                        text = "Failed to get guardians!",
                        style = MaterialTheme.typography.bodySmall,
                        fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            is GuardiansResult.NotSignIn -> {
                item(){
                    Text(
                        text = "Can't view guardians: not signed in!",
                        style = MaterialTheme.typography.bodySmall,
                        fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
fun GuardedList(
    guardeds: List<GuardedUiItemState>,
    onToggleFavorite: (String) -> Unit,
    onRequestDelete: (String) -> Unit,
    onViewSos: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 80.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(guardeds, key = { it.linkId }) { guarded ->
            SwipeToDeleteGuardianCard(
                name = guarded.fullName,
                isFavorite = guarded.isFavorite,
                onToggleFavorite = { onToggleFavorite(guarded.linkId) },
                onRequestDelete = { onRequestDelete(guarded.linkId) },
                trailingAction = if (guarded.hasActiveSos) {
                    {
                        Button(
                            onClick = { onViewSos(guarded.sosWalkId!!) },
                            colors = ButtonDefaults.filledTonalButtonColors()
                        ) {
                            Text("SOS")
                        }
                    }
                } else {
                    null
                }
            )
        }
    }
}

@Composable
private fun SwipeToDeleteGuardianCard(
    name: String,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onRequestDelete: () -> Unit,
    modifier: Modifier = Modifier,
    trailingAction: (@Composable () -> Unit)? = null
) {
    val dismissState = rememberSwipeToDismissBoxState()
    val coroutineScope = rememberCoroutineScope()

    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier.fillMaxWidth(),
        enableDismissFromStartToEnd = true,
        enableDismissFromEndToStart = false,
        onDismiss = { direction ->
            if (direction == SwipeToDismissBoxValue.StartToEnd) {
                onRequestDelete()
                coroutineScope.launch {
                    dismissState.reset()
                }
            }
        },
        backgroundContent = {
            val isSwipingRight = dismissState.targetValue == SwipeToDismissBoxValue.StartToEnd ||
                dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(24.dp))
                    .background(if (isSwipingRight) MaterialTheme.colorScheme.error else Color.Transparent)
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (isSwipingRight) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Remove",
                        tint = MaterialTheme.colorScheme.onError
                    )
                }
            }
        }
    ) {
        GuardianCard(
            name = name,
            isFavorite = isFavorite,
            onToggleFavorite = onToggleFavorite,
            trailingAction = trailingAction
        )
    }
}

@Composable
fun GuardianCard(
    name: String,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
    trailingAction: (@Composable () -> Unit)? = null
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.primary
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.LightGray)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Text(
                text = name,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.weight(1f)
            )
            trailingAction?.invoke()
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    painter = painterResource(
                        if (isFavorite) R.drawable.ic_star else R.drawable.ic_star_border
                    ),
                    contentDescription = if (isFavorite) "Remove from favorites" else "Add to favorites",
                    tint = if (isFavorite) Color(0xFFFFD54F) else MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }
}

@Composable
private fun AddGuardianDialog(
    isAdding: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val emailState = rememberTextFieldState()

    AlertDialog(
        onDismissRequest = { if (!isAdding) onDismiss() },
        title = { Text("Add Guardian") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LumaTextField(
                    state = emailState,
                    label = "Guardian Email",
                    maxHeightInLines = 1
                )
                if (errorMessage != null) {
                    Text(
                        text = errorMessage,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(emailState.text.toString()) },
                enabled = !isAdding
            ) {
                Text(if (isAdding) "Adding..." else "Add")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isAdding
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun PendingRequestsDialog(
    requests: List<GuardianRequest>,
    onAccept: (String) -> Unit,
    onDecline: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pending Requests") },
        text = {
            if (requests.isEmpty()) {
                Text("No pending requests.")
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(requests, key = { it.linkId }) { request ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = request.walkerFullName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    if (request.walkerEmail.isNotBlank()) {
                                        Text(
                                            text = request.walkerEmail,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                    Text(
                                        text = "Wants to add you as a guardian",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = { onAccept(request.linkId) },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Accept",
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Accept")
                                    }
                                    OutlinedButton(
                                        onClick = { onDecline(request.linkId) },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            contentColor = MaterialTheme.colorScheme.error
                                        )
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Decline",
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Decline")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@Preview
@Composable
fun GuardiansScreenPreview() {
    LumaTheme {
        LumaAppPreviewScaffold {
            GuardiansContent()
        }
    }
}
