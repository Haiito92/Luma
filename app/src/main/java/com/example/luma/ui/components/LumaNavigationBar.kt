package com.example.luma.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun LumaNavigationBar(
    currentRoute: String?,
    onNavigate: (String) -> Unit,
    pendingGuardiansCount: Int = 0
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 4.dp,
            shadowElevation = 6.dp
        ) {
            NavigationBar(
                modifier = Modifier.height(68.dp),
                containerColor = Color.Transparent,
                tonalElevation = 0.dp,
                windowInsets = WindowInsets(0, 0, 0, 0)
            ) {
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
    }
}
