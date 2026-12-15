package com.example.luma.ui.guardians

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.luma.data.local.auth.LumaUser
import com.example.luma.data.local.guardian.GuardianRequest
import com.example.luma.data.local.guardian.GuardiansResult
import com.example.luma.ui.app.LumaAppPreviewScaffold
import com.example.luma.ui.components.LumaTextField
import com.example.luma.ui.theme.LumaTheme
import kotlinx.coroutines.launch

@Composable
fun GuardiansScreen(
    onViewWalk: (String) -> Unit,
    onOpenProfile: () -> Unit = {},
    viewModel: GuardiansViewModel = viewModel(factory = GuardiansViewModelFactory)
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val guardiansResult by viewModel.guardiansResult.collectAsStateWithLifecycle()
    val guarded by viewModel.guarded.collectAsStateWithLifecycle()
    val pendingRequests by viewModel.pendingRequests.collectAsStateWithLifecycle()

    GuardiansContent(
        state = state,
        currentUser = currentUser,
        guardiansResult = guardiansResult,
        guardeds = guarded,
        pendingRequests = pendingRequests,
        onOpenProfile = onOpenProfile,
        onGuardiansTabClick = { viewModel.onTabSelected(GuardiansTab.Guardians) },
        onGuardedTabClick = { viewModel.onTabSelected(GuardiansTab.Guarded) },
        onOpenAddGuardian = viewModel::onOpenAddGuardian,
        onDismissAddGuardian = viewModel::onDismissAddGuardian,
        onAddGuardian = viewModel::onAddGuardian,
        onOpenPendingRequests = viewModel::onOpenPendingRequests,
        onDismissPendingRequests = viewModel::onDismissPendingRequests,
        onAcceptGuardianRequest = viewModel::onAcceptGuardianRequest,
        onDeclineGuardianRequest = viewModel::onDeclineGuardianRequest,
        onSetGuardianFavorite = viewModel::onSetGuardianFavorite,
        onSetGuardedFavorite = viewModel::onSetGuardedFavorite,
        onRemoveContact = viewModel::onRemoveGuardian,
        onViewWalk = onViewWalk,
        onRequestRemoveContact = viewModel::onRequestRemoveGuardian,
        onDismissRemoveContact = viewModel::onDismissRemoveGuardian,
    )
}

@Composable
fun GuardiansContent(
    state: GuardiansUiState = GuardiansUiState(),
    currentUser: LumaUser? = null,
    guardiansResult: GuardiansResult = GuardiansResult.NotSignIn,
    guardeds: List<GuardedUiItemState> = emptyList(),
    pendingRequests: List<GuardianRequest> = emptyList(),
    onOpenProfile: () -> Unit = {},
    onGuardiansTabClick: () -> Unit = {},
    onGuardedTabClick: () -> Unit = {},
    onOpenAddGuardian: () -> Unit = {},
    onDismissAddGuardian: () -> Unit = {},
    onAddGuardian: (String) -> Unit = {},
    onOpenPendingRequests: () -> Unit = {},
    onDismissPendingRequests: () -> Unit = {},
    onAcceptGuardianRequest: (String) -> Unit = {},
    onDeclineGuardianRequest: (String) -> Unit = {},
    onSetGuardianFavorite: (String, Boolean) -> Unit = { _, _ -> },
    onSetGuardedFavorite: (String, Boolean) -> Unit = { _, _ -> },
    onRemoveContact: (String) -> Unit = {},
    onViewWalk: (String) -> Unit = {},
    onRequestRemoveContact: (String) -> Unit = {},
    onDismissRemoveContact: () -> Unit = {},
) {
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
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TabSelectorButton(
                    text = "Guardians",
                    selected = state.selectedTab == GuardiansTab.Guardians,
                    onClick = onGuardiansTabClick,
                    showNotification = false,
                    modifier = Modifier.weight(1f)
                )
                TabSelectorButton(
                    text = "Guarded",
                    selected = state.selectedTab == GuardiansTab.Guarded,
                    onClick = onGuardedTabClick,
                    showNotification = pendingRequests.isNotEmpty(),
                    modifier = Modifier.weight(1f)
                )
                ProfileAvatarButton(
                    currentUser = currentUser,
                    onClick = onOpenProfile
                )
            }

            when (state.selectedTab) {
                GuardiansTab.Guardians -> {
                    GuardiansList(
                        guardiansResult = guardiansResult,
                        onSetFavorite = onSetGuardianFavorite,
                        onRequestDelete = onRequestRemoveContact
                    )
                }
                GuardiansTab.Guarded -> {
                    GuardedList(
                        guardeds = guardeds,
                        onSetFavorite = onSetGuardedFavorite,
                        onRequestDelete = onRequestRemoveContact,
                        onViewWalk = onViewWalk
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

    state.pendingDeleteLinkId?.let { linkId ->
        AlertDialog(
            onDismissRequest = onDismissRemoveContact,
            title = { Text("Remove Guardian") },
            text = { Text("Are you sure you want to remove this guardian?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRemoveContact(linkId)
                    }
                ) {
                    Text("Remove", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissRemoveContact) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ProfileAvatarButton(
    currentUser: LumaUser?,
    onClick: () -> Unit
) {
    val profileFullName = listOfNotNull(
        currentUser?.name?.takeIf { it.isNotBlank() },
        currentUser?.lastName?.takeIf { it.isNotBlank() }
    ).joinToString(" ").ifBlank { "Luma User" }

    Surface(
        onClick = onClick,
        modifier = Modifier.size(44.dp),
        shape = CircleShape,
        tonalElevation = 4.dp,
        shadowElevation = 4.dp,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
    ) {
        UserAvatar(
            name = profileFullName,
            photoBase64 = currentUser?.photoBase64.orEmpty(),
            backgroundColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            size = 44.dp
        )
    }
}

@Composable
private fun TabSelectorButton(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    showNotification: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (selected) {
        Button(
            onClick = onClick,
            modifier = modifier,
            shape = RoundedCornerShape(16.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
        ) {
            androidx.compose.material3.BadgedBox(badge = { if (showNotification) Badge(containerColor = MaterialTheme.colorScheme.error) }) {
                Text(
                    text = text,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier,
            shape = RoundedCornerShape(16.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
        ) {
            androidx.compose.material3.BadgedBox(badge = { if (showNotification) Badge(containerColor = MaterialTheme.colorScheme.error) }) {
                Text(
                    text = text,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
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
    onSetFavorite: (String, Boolean) -> Unit,
    onRequestDelete: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 80.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when (guardiansResult) {
            is GuardiansResult.Success -> {
                val guardians = guardiansResult.guardians
                if (guardians.isEmpty()) {
                    item(key = "empty_guardians") {
                        EmptyContactsCard(
                            title = "No guardians yet",
                            subtitle = "Tap + to invite a trusted person."
                        )
                    }
                } else {
                    items(guardians, key = { it.linkId }) { guardian ->
                        SwipeToDeleteGuardianCard(
                            name = guardian.fullName,
                            roleLabel = "Trusted guardian",
                            isFavorite = guardian.isFavorite,
                            photoBase64 = guardian.photoBase64,
                            onToggleFavorite = { onSetFavorite(guardian.linkId, !guardian.isFavorite) },
                            onRequestDelete = { onRequestDelete(guardian.linkId) },
                            onViewWalk = {}
                        )
                    }
                }
            }

            is GuardiansResult.Failed -> {
                item(key = "failed_guardians") {
                    EmptyContactsCard(
                        title = "Failed to load guardians",
                        subtitle = "Please check your connection and try again."
                    )
                }
            }

            is GuardiansResult.NotSignIn -> {
                item(key = "not_signed_in_guardians") {
                    EmptyContactsCard(
                        title = "Not signed in",
                        subtitle = "Sign in to view and manage your guardians."
                    )
                }
            }
        }
    }
}

@Composable
fun GuardedList(
    guardeds: List<GuardedUiItemState>,
    onSetFavorite: (String, Boolean) -> Unit,
    onRequestDelete: (String) -> Unit,
    onViewWalk: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 80.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (guardeds.isEmpty()) {
            item(key = "empty_guarded") {
                EmptyContactsCard(
                    title = "No guarded contacts yet",
                    subtitle = "Accepted invitations will appear here."
                )
            }
        } else {
            items(guardeds, key = { it.linkId }) { guarded ->
                SwipeToDeleteGuardianCard(
                    name = guarded.fullName,
                    roleLabel = "Protected contact",
                    isFavorite = guarded.isFavorite,
                    photoBase64 = guarded.photoBase64,
                    hasActiveWalk = guarded.hasActiveWalk,
                    hasActiveSos = guarded.hasActiveSos,
                    onViewWalk = { onViewWalk(guarded.activeWalkId!!) },
                    onToggleFavorite = { onSetFavorite(guarded.linkId, !guarded.isFavorite) },
                    onRequestDelete = { onRequestDelete(guarded.linkId) }
                )
            }
        }
    }
}

@Composable
private fun SwipeToDeleteGuardianCard(
    name: String,
    roleLabel: String,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onRequestDelete: () -> Unit,
    modifier: Modifier = Modifier,
    photoBase64: String = "",
    hasActiveWalk: Boolean = false,
    hasActiveSos: Boolean = false,
    onViewWalk: () -> Unit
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
                    .clip(RoundedCornerShape(16.dp))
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
        GuardianContactCard(
            name = name,
            roleLabel = roleLabel,
            isFavorite = isFavorite,
            photoBase64 = photoBase64,
            hasActiveWalk = hasActiveWalk,
            hasActiveSos = hasActiveSos,
            onViewWalk = onViewWalk,
            onToggleFavorite = onToggleFavorite
        )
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
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Accept",
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Accept",
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { onDecline(request.linkId) },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            contentColor = MaterialTheme.colorScheme.error
                                        )
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Decline",
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Decline",
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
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
