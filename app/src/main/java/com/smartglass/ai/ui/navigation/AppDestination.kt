package com.smartglass.ai.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.ui.graphics.vector.ImageVector

sealed class AppDestination(
    val route: String,
    val title: String,
    val icon: ImageVector
) {
    object Home : AppDestination("home", "HOME", Icons.Default.Home)
    object Fop : AppDestination("fop", "FOP", Icons.Default.BarChart)
    object Profile : AppDestination("profile", "PROFILE", Icons.Default.AccountCircle)

    object Splash : AppDestination("splash", "Splash", Icons.Default.Home)
    object Login : AppDestination("login", "Login", Icons.Default.Home)
    object InterestedItems : AppDestination("interested_items", "Interested Items", Icons.Default.Home)
    object ConnectedDevices : AppDestination("connected_devices", "Pair Devices", Icons.Default.Home)
    object DeviceControl : AppDestination("device_control/{deviceId}", "Device Control", Icons.Default.Home)
    object Settings : AppDestination("settings", "Settings", Icons.Default.Home)
    object About : AppDestination("about", "About", Icons.Default.Home)
    object Orders : AppDestination("orders", "Orders", Icons.Default.Home)
    object Diagnostics : AppDestination("diagnostics", "Diagnostics", Icons.Default.BarChart)

    companion object {
        fun getBottomNavDestinations(): List<AppDestination> {
            return listOf(Home, Fop, Profile)
        }
    }
}
