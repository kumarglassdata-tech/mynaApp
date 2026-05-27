package com.smartglass.ai

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.smartglass.ai.data.SessionPreferences
import com.smartglass.ai.engine.glasses.BluetoothPermissionHelper
import com.smartglass.ai.ui.navigation.AppBottomBar
import com.smartglass.ai.ui.navigation.AppDestination
import com.smartglass.ai.ui.navigation.AppDrawer
import com.smartglass.ai.ui.navigation.AppNavGraph
import com.smartglass.ai.ui.theme.SmartGlassAppTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var connectionManager: RuntimeConnectionManager

    @Inject
    lateinit var sessionPreferences: SessionPreferences

    private val viewModel: SessionViewModel by viewModels()

    private val serviceIntent by lazy {
        Intent(this, SmartGlassForegroundService::class.java)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        setContent {
            SmartGlassAppTheme {
                val sessionState by viewModel.uiState.collectAsState()
                val navController = rememberNavController()
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route
                val drawerState = rememberDrawerState(DrawerValue.Closed)
                val scope = rememberCoroutineScope()
                var permissionsReady by remember { mutableStateOf(hasBluetoothPermissions()) }

                val enableBluetoothLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.StartActivityForResult()
                ) {
                    if (BluetoothAdapter.getDefaultAdapter()?.isEnabled == true) {
                        viewModel.startDiscovery()
                    }
                }

                val bluetoothPermissionLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestMultiplePermissions()
                ) { result ->
                    permissionsReady = BluetoothPermissionHelper.hasScanPermissions(this@MainActivity)
                    if (permissionsReady) {
                        ensureServiceRunning()
                        connectionManager.bind(this@MainActivity)
                    }
                }

                val optionalPermissionLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestMultiplePermissions()
                ) { _ ->
                    ensureServiceRunning()
                    connectionManager.bind(this@MainActivity)
                }

                LaunchedEffect(Unit) {
                    requestStartupPermissions(
                        onBluetoothReady = {
                            permissionsReady = true
                            ensureServiceRunning()
                        },
                        launchBluetooth = { bluetoothPermissionLauncher.launch(BluetoothPermissionHelper.requiredScanPermissions()) },
                        launchOptional = { optionalPermissionLauncher.launch(buildOptionalPermissions()) }
                    )
                }

                LaunchedEffect(sessionPreferences.isLoggedIn) {
                    if (!sessionPreferences.isLoggedIn) return@LaunchedEffect
                    val route = navController.currentDestination?.route ?: return@LaunchedEffect
                    if (route == AppDestination.Splash.route || route == AppDestination.Login.route) {
                        navController.navigate(AppDestination.Home.route) {
                            popUpTo(AppDestination.Splash.route) { inclusive = true }
                        }
                    }
                }

                LaunchedEffect(currentRoute, permissionsReady) {
                    if (currentRoute == AppDestination.ConnectedDevices.route && permissionsReady) {
                        connectionManager.bind(this@MainActivity)
                        if (BluetoothAdapter.getDefaultAdapter()?.isEnabled != true) {
                            enableBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                        } else {
                            viewModel.startDiscovery()
                        }
                    }
                }

                val showBottomBar = currentRoute != null && currentRoute !in listOf(
                    AppDestination.Splash.route,
                    AppDestination.Login.route
                )

                ModalNavigationDrawer(
                    drawerState = drawerState,
                    gesturesEnabled = showBottomBar,
                    drawerContent = {
                        AppDrawer(
                            onNavigate = { route ->
                                navController.navigate(route) {
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onClose = { scope.launch { drawerState.close() } }
                        )
                    }
                ) {
                    val startRoute = remember {
                    if (sessionPreferences.isLoggedIn) AppDestination.Home.route 
                    else AppDestination.Splash.route
                }

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    bottomBar = {
                        if (showBottomBar) {
                            AppBottomBar(
                                navController = navController,
                                onRequestBluetoothScan = {
                                    if (!BluetoothPermissionHelper.hasScanPermissions(this@MainActivity)) {
                                        bluetoothPermissionLauncher.launch(
                                            BluetoothPermissionHelper.requiredScanPermissions()
                                        )
                                    } else if (BluetoothAdapter.getDefaultAdapter()?.isEnabled != true) {
                                        enableBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                                    } else {
                                        viewModel.startDiscovery()
                                    }
                                }
                            )
                        }
                    }
                ) { innerPadding ->
                    AppNavGraph(
                        navController = navController,
                        state = sessionState,
                        viewModel = viewModel,
                        sessionPreferences = sessionPreferences,
                        skipSplash = savedInstanceState != null,
                        onOpenDrawer = { scope.launch { drawerState.open() } },
                        onRequestBluetoothPermissions = {
                            bluetoothPermissionLauncher.launch(BluetoothPermissionHelper.requiredScanPermissions())
                        },
                        modifier = Modifier.padding(innerPadding)
                    )
                }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        ensureServiceRunning()
        connectionManager.bind(this)
    }

    private fun ensureServiceRunning() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }
    }

    private fun hasBluetoothPermissions(): Boolean =
        BluetoothPermissionHelper.hasScanPermissions(this)

    private fun requestStartupPermissions(
        onBluetoothReady: () -> Unit,
        launchBluetooth: () -> Unit,
        launchOptional: () -> Unit
    ) {
        when {
            !hasBluetoothPermissions() -> launchBluetooth()
            else -> {
                onBluetoothReady()
                val optional = buildOptionalPermissions()
                val needsOptional = optional.any {
                    ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
                }
                if (needsOptional) launchOptional() else ensureServiceRunning()
            }
        }
    }

    private fun buildOptionalPermissions(): Array<String> {
        return mutableListOf(
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.NEARBY_WIFI_DEVICES)
            }
        }.toTypedArray()
    }
}
