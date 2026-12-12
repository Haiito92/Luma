package com.example.luma.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

@Composable
fun LumaNavigationBar(
    currentRoute: String?,
    onNavigate: (String) -> Unit,
    pendingGuardiansCount: Int = 0
) {
    NavigationBar {
        NavigationBarItem(
            selected = currentRoute == "settings",
            onClick = { onNavigate("settings") },
            icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
        )
        NavigationBarItem(
            selected = currentRoute == "map",
            onClick = { onNavigate("map") },
            icon = { Icon(Icons.Default.Home, contentDescription = "Home") },
        )
        NavigationBarItem(
            selected = currentRoute == "guardians",
            onClick = { onNavigate("guardians") },
            icon = {
                BadgedBox(
                    badge = {
                        if (pendingGuardiansCount > 0) {
                            Badge {
                                Text(pendingGuardiansCount.toString())
                            }
                        }
                    }
                ) {
                    Icon(Icons.Default.Contacts, contentDescription = "Guardians")
                }
            },
        )
    }
}
