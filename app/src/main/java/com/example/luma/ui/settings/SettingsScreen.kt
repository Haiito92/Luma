package com.example.luma.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.luma.ui.app.LumaAppPreviewScaffold
import com.example.luma.ui.components.LumaDropdownItem
import com.example.luma.ui.components.LumaTextButton
import com.example.luma.ui.components.LumaToggleItem
import com.example.luma.ui.theme.LumaTheme

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModelFactory),
) {
    val nightMode by viewModel.nightMode.collectAsStateWithLifecycle()
    val selectedColorBlindness by viewModel.selectedColorBlindness.collectAsStateWithLifecycle()
    val isDeletingAccount by viewModel.isDeletingAccount.collectAsStateWithLifecycle()
    val deleteAccountError by viewModel.deleteAccountError.collectAsStateWithLifecycle()
    val activeDebugLocation by viewModel.activeDebugLocation.collectAsStateWithLifecycle()
    val isDebugDialogOpen by viewModel.isDebugDialogOpen.collectAsStateWithLifecycle()

    SettingsContent(
        nightMode = nightMode,
        onNightModeChanged = viewModel::onNightModeChanged,
        colorBlindnessOptions = viewModel.colorBlindnessOptions,
        selectedColorBlindness = selectedColorBlindness,
        onColorBlindnessSelected = viewModel::onColorBlindnessSelected,
        isBerlinDebugActive = activeDebugLocation != null,
        isDebugDialogOpen = isDebugDialogOpen,
        onOpenDebugDialog = viewModel::onOpenDebugLocationDialog,
        onDismissDebugDialog = viewModel::onDismissDebugLocationDialog,
        onSelectBerlinDebug = viewModel::onSelectBerlinDebugLocation,
        onUseRealDeviceGps = viewModel::onUseRealDeviceGps,
        isDeletingAccount = isDeletingAccount,
        deleteAccountError = deleteAccountError,
        onLogOut = { viewModel.onLogOut() },
        onDeleteAccount = { viewModel.onDeleteAccount() }
    )
}

@Composable
fun SettingsContent(
    nightMode: Boolean = false,
    onNightModeChanged: (Boolean) -> Unit = {},
    colorBlindnessOptions: List<String> = listOf("None", "Protanopia", "Deuteranopia", "Tritanopia"),
    selectedColorBlindness: String = "None",
    onColorBlindnessSelected: (String) -> Unit = {},
    isBerlinDebugActive: Boolean = false,
    isDebugDialogOpen: Boolean = false,
    onOpenDebugDialog: () -> Unit = {},
    onDismissDebugDialog: () -> Unit = {},
    onSelectBerlinDebug: () -> Unit = {},
    onUseRealDeviceGps: () -> Unit = {},
    isDeletingAccount: Boolean = false,
    deleteAccountError: String? = null,
    onLogOut: () -> Unit = {},
    onDeleteAccount: () -> Unit = {}
) {
    var showDeleteConfirmation by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Settings",
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        LumaToggleItem(
            title = "NightMode",
            checked = nightMode,
            onCheckedChange = onNightModeChanged
        )

        LumaDropdownItem(
            title = "Color blindness",
            options = colorBlindnessOptions,
            selectedOption = selectedColorBlindness,
            onOptionSelected = onColorBlindnessSelected
        )

        Surface(
            onClick = onOpenDebugDialog,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = if (isBerlinDebugActive) {
                MaterialTheme.colorScheme.tertiaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.MyLocation,
                    contentDescription = null
                )
                Column {
                    Text(
                        text = "Debug GPS",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = if (isBerlinDebugActive) "Berlin (Tiergarten)" else "Real device GPS",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (deleteAccountError != null) {
            Text(
                text = deleteAccountError,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        LumaTextButton(
            text = "Log Out",
            onClick = onLogOut,
            enabled = !isDeletingAccount
        )
        LumaTextButton(
            text = if (isDeletingAccount) "Deleting account..." else "Delete account",
            onClick = { showDeleteConfirmation = true },
            enabled = !isDeletingAccount
        )
    }

    if (isDebugDialogOpen) {
        AlertDialog(
            onDismissRequest = onDismissDebugDialog,
            title = { Text("Debug GPS Location") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!isBerlinDebugActive) {
                        Button(
                            onClick = onUseRealDeviceGps,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Use real device GPS")
                        }
                    } else {
                        OutlinedButton(
                            onClick = onUseRealDeviceGps,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Use real device GPS")
                        }
                    }

                    if (isBerlinDebugActive) {
                        Button(
                            onClick = onSelectBerlinDebug,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Berlin (Tiergarten)")
                        }
                    } else {
                        OutlinedButton(
                            onClick = onSelectBerlinDebug,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Berlin (Tiergarten)")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissDebugDialog) {
                    Text("Close")
                }
            }
        )
    }

    if (showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            title = { Text("Delete Account") },
            text = { Text("Are you sure you want to permanently delete your account and all your guardian links?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirmation = false
                        onDeleteAccount()
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmation = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Preview
@Composable
fun SettingsScreenPreview() {
    LumaTheme {
        LumaAppPreviewScaffold {
            SettingsContent()
        }
    }
}
