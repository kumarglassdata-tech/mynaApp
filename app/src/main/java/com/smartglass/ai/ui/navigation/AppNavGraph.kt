package com.smartglass.ai.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.smartglass.ai.SessionViewModel
import com.smartglass.ai.core.domain.runtime.SessionState
import com.smartglass.ai.data.SessionPreferences
import com.smartglass.ai.ui.auth.LoginScreen
import com.smartglass.ai.ui.dashboard.DashboardScreen
import com.smartglass.ai.ui.devices.DeviceControlScreen
import com.smartglass.ai.ui.devices.DevicesScreen
import com.smartglass.ai.ui.diagnostics.DiagnosticsScreen
import com.smartglass.ai.ui.home.AboutScreen
import com.smartglass.ai.ui.home.HomeScreen
import com.smartglass.ai.ui.home.InterestedItemsScreen
import com.smartglass.ai.ui.orders.OrdersScreen
import com.smartglass.ai.ui.profile.ProfileScreen
import com.smartglass.ai.ui.settings.SettingsScreen
import com.smartglass.ai.ui.splash.SplashScreen

@Composable
fun AppNavGraph(
    navController: NavHostController,
    state: SessionState,
    viewModel: SessionViewModel,
    sessionPreferences: SessionPreferences,
    skipSplash: Boolean = false,
    onOpenDrawer: () -> Unit = {},
    onRequestBluetoothPermissions: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val startRoute = when {
        sessionPreferences.isLoggedIn -> AppDestination.Home.route
        else -> AppDestination.Splash.route
    }

    NavHost(
        navController = navController,
        startDestination = if (skipSplash) AppDestination.Home.route else startRoute,
        modifier = modifier
    ) {
        composable(AppDestination.Splash.route) {
            SplashScreen(onNavigateToLogin = {
                navController.navigate(AppDestination.Login.route) {
                    popUpTo(AppDestination.Splash.route) { inclusive = true }
                }
            })
        }

        composable(AppDestination.Login.route) {
            LoginScreen(onLoginSuccess = {
                sessionPreferences.isLoggedIn = true
                navController.navigate(AppDestination.Home.route) {
                    popUpTo(AppDestination.Login.route) { inclusive = true }
                }
            })
        }

        composable(AppDestination.Home.route) {
            HomeScreen(
                onOpenDrawer = onOpenDrawer,
                onNavigateToInterested = { navController.navigate(AppDestination.InterestedItems.route) },
                onNavigateToDevices = { navController.navigate(AppDestination.ConnectedDevices.route) },
                onNavigateToSettings = { navController.navigate(AppDestination.Settings.route) },
                onNavigateToAbout = { navController.navigate(AppDestination.About.route) }
            )
        }
        
        composable(AppDestination.ConnectedDevices.route) {
            val scanStatus by viewModel.scanStatus.collectAsState()
            DevicesScreen(
                state = state,
                scanStatus = scanStatus,
                onScan = { viewModel.startDiscovery() },
                onRequestPermissions = onRequestBluetoothPermissions,
                onConnect = { address -> 
                    navController.navigate("device_control/$address")
                },
                onDisconnect = { viewModel.stopRuntime() }
            )
        }

        composable(
            route = AppDestination.DeviceControl.route,
            arguments = listOf(navArgument("deviceId") { type = NavType.StringType })
        ) { backStackEntry ->
            val deviceId = backStackEntry.arguments?.getString("deviceId") ?: "Unknown"
            DeviceControlScreen(
                deviceId = deviceId,
                state = state,
                onStartRuntime = { 
                    viewModel.connectToDevice(deviceId)
                    viewModel.startRuntime() 
                },
                onStopRuntime = { viewModel.stopRuntime() },
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(AppDestination.Fop.route) {
            DashboardScreen(
                state = state,
                onStartRuntime = { viewModel.startRuntime() },
                onStopRuntime = { viewModel.stopRuntime() }
            )
        }

        composable(AppDestination.Diagnostics.route) {
            DiagnosticsScreen(state = state)
        }

        composable(AppDestination.Profile.route) {
            ProfileScreen(
                onNavigateToEditInfo = { },
                onNavigateToOrders = { navController.navigate(AppDestination.Orders.route) },
                onNavigateToInterested = { navController.navigate(AppDestination.InterestedItems.route) },
                onNavigateToDevices = { navController.navigate(AppDestination.ConnectedDevices.route) },
                onNavigateToSettings = { navController.navigate(AppDestination.Settings.route) },
                onNavigateToAbout = { navController.navigate(AppDestination.About.route) }
            )
        }

        composable(AppDestination.Settings.route) {
            SettingsScreen()
        }
        
        composable(AppDestination.InterestedItems.route) {
            InterestedItemsScreen(onNavigateBack = { navController.popBackStack() })
        }
        
        composable(AppDestination.About.route) {
            AboutScreen(onNavigateBack = { navController.popBackStack() })
        }

        composable(AppDestination.Orders.route) {
            OrdersScreen(onNavigateBack = { navController.popBackStack() })
        }
    }
}
