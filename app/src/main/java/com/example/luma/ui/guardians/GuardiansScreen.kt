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
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.luma.R
import com.example.luma.data.local.guardian.Guardian
import com.example.luma.data.local.guardian.GuardianRequest
import com.example.luma.ui.app.LumaAppPreviewScaffold
import com.example.luma.ui.components.LumaTextField
import com.example.luma.ui.theme.LumaTheme

@Composable
fun GuardiansScreen(
    onViewSos: (String) -> Unit,
    viewModel: GuardiansViewModel = viewModel(factory = GuardiansViewModelFactory)
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val guardians by viewModel.guardians.collectAsStateWithLifecycle()
    val guarded by viewModel.guarded.collectAsStateWithLifecycle()
    val pendingRequests by viewModel.pendingRequests.collectAsStateWithLifecycle()

    GuardiansContent(
        state = state,
        guardians = guardians,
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
    guardians: List<Guardian> = emptyList(),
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
    var revealedDeleteLinkId by remember(state.selectedTab) { mutableStateOf<String?>(null) }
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
                        guardians = guardians,
                        revealedDeleteLinkId = revealedDeleteLinkId,
                        onCardClick = { linkId ->
                            revealedDeleteLinkId = if (revealedDeleteLinkId == linkId) null else linkId
                        },
                        onToggleFavorite = onToggleFavorite,
                        onRequestDelete = { linkId -> pendingDeleteLinkId = linkId }
                    )
                }
                GuardiansTab.Guarded -> {
                    GuardedList(
                        guardeds = guardeds,
                        revealedDeleteLinkId = revealedDeleteLinkId,
                        onCardClick = { linkId ->
                            revealedDeleteLinkId = if (revealedDeleteLinkId == linkId) null else linkId
                        },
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
                        if (revealedDeleteLinkId == linkId) {
                            revealedDeleteLinkId = null
                        }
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
    guardians: List<Guardian>,
    revealedDeleteLinkId: String?,
    onCardClick: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onRequestDelete: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 80.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(guardians, key = { it.linkId }) { guardian ->
            GuardianCard(
                name = guardian.fullName,
                isFavorite = guardian.isFavorite,
                showDelete = revealedDeleteLinkId == guardian.linkId,
                onClick = { onCardClick(guardian.linkId) },
                onToggleFavorite = { onToggleFavorite(guardian.linkId) },
                onRequestDelete = { onRequestDelete(guardian.linkId) }
            )
        }
    }
}

@Composable
fun GuardedList(
    guardeds: List<GuardedUiItemState>,
    revealedDeleteLinkId: String?,
    onCardClick: (String) -> Unit,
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
            GuardianCard(
                name = guarded.fullName,
                isFavorite = guarded.isFavorite,
                showDelete = revealedDeleteLinkId == guarded.linkId,
                onClick = { onCardClick(guarded.linkId) },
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
fun GuardianCard(
    name: String,
    isFavorite: Boolean,
    showDelete: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRequestDelete: () -> Unit,
    modifier: Modifier = Modifier,
    trailingAction: (@Composable () -> Unit)? = null
) {
    Surface(
        onClick = onClick,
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
            if (showDelete) {
                IconButton(onClick = onRequestDelete) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Remove",
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }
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
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(requests, key = { it.linkId }) { request ->
                        ListItem(
                            headlineContent = { Text(request.walkerFullName) },
                            trailingContent = {
                                Row {
                                    IconButton(onClick = { onAccept(request.linkId) }) {
                                        Icon(Icons.Default.Check, contentDescription = "Accept")
                                    }
                                    IconButton(onClick = { onDecline(request.linkId) }) {
                                        Icon(Icons.Default.Close, contentDescription = "Decline")
                                    }
                                }
                            }
                        )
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
