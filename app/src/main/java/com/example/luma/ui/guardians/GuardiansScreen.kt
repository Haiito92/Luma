package com.example.luma.ui.guardians

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.luma.data.local.guardian.Guarded
import com.example.luma.data.local.guardian.Guardian
import com.example.luma.data.local.guardian.GuardianRequest
import com.example.luma.data.local.guardian.GuardiansResult
import com.example.luma.ui.app.LumaAppPreviewScaffold
import com.example.luma.ui.components.LumaTextButton
import com.example.luma.ui.theme.LumaTheme

@Composable
fun GuardiansScreen(
    onViewSos: (String) -> Unit,
    viewModel: GuardiansViewModel = viewModel(factory = GuardiansViewModelFactory)
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val guardiansResult by viewModel.guardians.collectAsStateWithLifecycle()
    val guarded by viewModel.guarded.collectAsStateWithLifecycle()
    val pendingRequests by viewModel.pendingRequests.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.onBackToContacts()
    }

    BackHandler(enabled = state !is GuardiansUiState.ViewingContacts) {
        viewModel.onBackToContacts()
    }

    when (val currentState = state) {
        is GuardiansUiState.ViewingContacts -> {
            GuardiansContent(
                selectedTab = currentState.selectedTab,
                guardiansResult = guardiansResult,
                guardeds = guarded,
                onGuardiansTabClick = { viewModel.onTabSelected(GuardiansTab.Guardians) },
                onGuardedTabClick = { viewModel.onTabSelected(GuardiansTab.Guarded) },
                onAddGuardiansClick = viewModel::onOpenAddGuardian,
                onViewPendingRequestClick = viewModel::onOpenViewPendingRequests,
                onRemoveContact = viewModel::onRemoveGuardian,
                onViewSos
            )
        }

        is GuardiansUiState.AddingGuardian -> {
            AddGuardiansContent(viewModel::onAddGuardian)
        }

        is GuardiansUiState.ViewingPendingRequests -> {
            PendingRequest(
                pendingRequests,
                viewModel::onAcceptGuardianRequest,
                viewModel::onDeclineGuardianRequest
            )
        }
    }
}

@Composable
fun GuardiansContent(
    selectedTab: GuardiansTab = GuardiansTab.Guardians,
    guardiansResult: GuardiansResult = GuardiansResult.NotSignIn,
    guardeds: List<GuardedUiItemState> = emptyList(),
    onGuardiansTabClick: () -> Unit = {},
    onGuardedTabClick: () -> Unit = {},
    onAddGuardiansClick: () -> Unit = {},
    onViewPendingRequestClick: () -> Unit = {},
    onRemoveContact: (String) -> Unit = {},
    onViewSos: (String) -> Unit = {},
) {
    Scaffold(
        floatingActionButton = {
            when (selectedTab){
                GuardiansTab.Guardians -> {
                    GuardianFloatingActionButton(onAddGuardiansClick)
                }
                GuardiansTab.Guarded -> {
                    GuardedFloatingActionButton(onViewPendingRequestClick)
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LumaTextButton(
                    text = "Guardians",
                    onClick = onGuardiansTabClick,
                    modifier = Modifier.weight(1f)
                )
                LumaTextButton(
                    text = "Guarded",
                    onClick = onGuardedTabClick,
                    modifier = Modifier.weight(1f)
                )
            }

            when (selectedTab){
                GuardiansTab.Guardians -> {
                    GuardiansList(
                        guardiansResult,
                        onRemoveContact
                    )
                }
                GuardiansTab.Guarded -> {
                    GuardedList(
                        guardeds,
                        onRemoveContact,
                        onViewSos
                    )
                }
            }
        }
    }
}

@Composable
fun GuardianFloatingActionButton(
    onAddGuardiansClick: () -> Unit
){
    FloatingActionButton(onClick ={
        onAddGuardiansClick()
    }) {
        Icon(Icons.Default.Add, contentDescription = "Add Guardian")
    }
}

@Composable
fun GuardiansList(
    guardiansResult: GuardiansResult,
    onRemoveContact: (String) -> Unit
){
    Column(modifier = Modifier.fillMaxSize()){
        LazyColumn(
            modifier = Modifier.weight(1.0f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            when(guardiansResult){
                is GuardiansResult.Success -> {

                    val guardians = guardiansResult.guardians
                    items(guardians) { guardian ->
                        GuardianItem(
                            name = guardian.fullName,
                            linkId = guardian.linkId,
                            onRemoveContact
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
}

@Composable
fun GuardianItem(
    name: String,
    linkId: String,
    onRemoveContact: (String) -> Unit,
    modifier: Modifier = Modifier,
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
                color = MaterialTheme.colorScheme.onPrimary
            )
            IconButton({}) {
                IconButton(onClick = { onRemoveContact(linkId) }) { Icon(Icons.Default.Close, contentDescription = "Remove") }
            }
        }
    }
}

@Composable
fun GuardedFloatingActionButton(
    onViewPendingRequestClick: () -> Unit,
){
    FloatingActionButton(onClick ={
        onViewPendingRequestClick()
    }) {
        Icon(Icons.Default.Notifications, contentDescription = "View pending request")
    }
}

@Composable
fun GuardedList(
    guardeds: List<GuardedUiItemState>,
    onRemoveContact: (String) -> Unit,
    onViewSos: (String) -> Unit
){
    Column(modifier = Modifier.fillMaxSize()){
        LazyColumn(
            modifier = Modifier.weight(1.0f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(guardeds) { guarded ->
                GuardedItem(
                    guarded,
                    onRemoveContact,
                    onViewSos
                )
            }
        }
    }
}

@Composable
fun GuardedItem(
    guardedUiItemState: GuardedUiItemState,
    onRemoveContact: (String) -> Unit,
    onViewSos: (String) -> Unit,
    modifier: Modifier = Modifier,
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
                text = guardedUiItemState.fullName,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onPrimary
            )
            IconButton({}) {
                IconButton(onClick = { onRemoveContact(guardedUiItemState.linkId) }) { Icon(Icons.Default.Close, contentDescription = "Remove") }
            }

            if(guardedUiItemState.hasActiveSos){
                Button({
                    onViewSos(guardedUiItemState.sosWalkId!!)
                },
                    colors = ButtonDefaults.filledTonalButtonColors()) {
                    Text("SOS")
                }
            }
        }
    }
}

@Composable
fun PendingRequest(
    requests: List<GuardianRequest>,
    onAcceptGuardianRequest: (String) -> Unit,
    onDeclineGuardianRequest: (String) -> Unit,
){
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Pending Requests",
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(requests) { request ->
                ListItem(
                    headlineContent = {
                        Text(request.walkerFullName)
                    },
                    trailingContent = {
                        Row {
                            IconButton(onClick = { onAcceptGuardianRequest(request.linkId)  }){ Icon(Icons.Default.Check, contentDescription = "Accept") }
                            IconButton(onClick = { onDeclineGuardianRequest(request.linkId) }) { Icon(Icons.Default.Close, contentDescription = "Decline") }
                        }
                    }
                )
            }
        }
    }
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
