package com.smartglass.ai.ui.navigation

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

@Composable
fun AppDrawer(
    onNavigate: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    ModalDrawerSheet(modifier = modifier.width(280.dp)) {
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "Smart Glass",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = 24.dp)
        )
        Text(
            text = "Medical Runtime",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
        )
        HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))
        DrawerItem("Pair devices", Icons.Default.Bluetooth, AppDestination.ConnectedDevices.route, onNavigate, onClose)
        DrawerItem("Home", Icons.Default.Home, AppDestination.Home.route, onNavigate, onClose)
        DrawerItem("Live Session (FOP)", Icons.Default.BarChart, AppDestination.Fop.route, onNavigate, onClose)
        DrawerItem("Connected Devices", Icons.Default.Devices, AppDestination.ConnectedDevices.route, onNavigate, onClose)
        DrawerItem("Diagnostics", Icons.Default.MonitorHeart, AppDestination.Diagnostics.route, onNavigate, onClose)
        DrawerItem("Settings", Icons.Default.Settings, AppDestination.Settings.route, onNavigate, onClose)
        DrawerItem("Profile", Icons.Default.AccountCircle, AppDestination.Profile.route, onNavigate, onClose)
        DrawerItem("About", Icons.Default.Info, AppDestination.About.route, onNavigate, onClose)
    }
}

@Composable
private fun DrawerItem(
    label: String,
    icon: ImageVector,
    route: String,
    onNavigate: (String) -> Unit,
    onClose: () -> Unit
) {
    NavigationDrawerItem(
        label = { Text(label) },
        selected = false,
        onClick = {
            onClose()
            onNavigate(route)
        },
        icon = { Icon(icon, contentDescription = label) },
        modifier = Modifier.padding(horizontal = 12.dp)
    )
}
