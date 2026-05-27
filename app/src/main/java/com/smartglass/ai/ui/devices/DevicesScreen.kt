package com.smartglass.ai.ui.devices

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartglass.ai.core.domain.glasses.DeviceLinkType
import com.smartglass.ai.engine.glasses.MetaGlassesMatcher
import com.smartglass.ai.core.domain.glasses.GlassesConnectionState
import com.smartglass.ai.core.domain.glasses.GlassesDevice
import com.smartglass.ai.core.domain.runtime.SessionState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DevicesScreen(
    state: SessionState,
    scanStatus: String,
    onScan: () -> Unit,
    onConnect: (String) -> Unit,
    onConnectMeta: () -> Unit = {},
    onDisconnect: () -> Unit,
    onRequestPermissions: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val tabs = listOf("Bluetooth", "Wi‑Fi")

    LaunchedEffect(Unit) {
        delay(400)
        onScan()
    }

    LaunchedEffect(state.discoveredDevices.size, state.bleConnectionState) {
        if (state.discoveredDevices.isNotEmpty()) {
            delay(30_000)
            onScan()
        }
    }

    val isScanning = state.bleConnectionState == GlassesConnectionState.Scanning
    val bleDevices = state.discoveredDevices.filter { it.linkType != DeviceLinkType.WIFI }
    val wifiDevices = state.discoveredDevices.filter { it.linkType == DeviceLinkType.WIFI }
    val shownDevices = if (selectedTab == 0) bleDevices else wifiDevices
    val metaDevice = remember(state.discoveredDevices) {
        MetaGlassesMatcher.findPreferred(state.discoveredDevices, "RB Meta019G")
    }
    val snackbarHostState = remember { SnackbarHostState() }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Connect Glasses", fontWeight = FontWeight.Bold)
                        Text(
                            scanStatus,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent
                ),
                actions = {
                    IconButton(onClick = onScan) {
                        Icon(Icons.Default.Refresh, contentDescription = "Scan again")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = modifier
                .padding(innerPadding)
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0xFFDBEAFE), Color(0xFFE0F2FE), Color(0xFFF0F9FF))
                        )
                    )
                    .padding(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Ray‑Ban Meta glasses",
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF1E40AF)
                    )
                    if (metaDevice != null) {
                        Text(
                            "Found: ${metaDevice.name} ${if (metaDevice.isBonded) "(paired)" else ""}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF166534)
                        )
                        Button(
                            onClick = {
                                onConnectMeta()
                                onConnect(metaDevice.address)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Connect ${metaDevice.name}")
                        }
                    } else {
                        Text(
                            "RB Meta019G not visible yet. Pair in Settings → Bluetooth, open Meta AI app, then Scan again.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF3B5F8F),
                            lineHeight = 18.sp
                        )
                        OutlinedButton(
                            onClick = onConnectMeta,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Find & connect RB Meta019G")
                        }
                    }
                }
            }

            if (isScanning) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.primaryContainer
                )
            }

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary
            ) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = {
                            Text(
                                "$title (${if (index == 0) bleDevices.size else wifiDevices.size})",
                                fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                if (shownDevices.isEmpty()) {
                    item {
                        EmptyScanState(
                            isScanning = isScanning,
                            isWifiTab = selectedTab == 1,
                            scanStatus = scanStatus,
                            onScan = onScan,
                            onRequestPermissions = onRequestPermissions
                        )
                    }
                } else {
                    items(shownDevices, key = { it.address }) { device ->
                        val isConnected = state.connectedDeviceName == device.name ||
                            state.connectedDeviceName == device.address ||
                            (state.bleConnectionState == GlassesConnectionState.Connected &&
                                state.connectedDeviceName != null &&
                                device.isBonded)

                        DeviceListItem(
                            device = device,
                            isConnected = isConnected,
                            isMetaGlasses = MetaGlassesMatcher.isMetaDevice(device.name),
                            onClick = {
                                if (device.linkType == DeviceLinkType.WIFI) {
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            "Wi‑Fi networks are for reference. Select a Bluetooth device to connect glasses."
                                        )
                                    }
                                } else {
                                    onConnect(device.address)
                                }
                            }
                        )
                    }
                }
            }

            if (state.bleConnectionState != GlassesConnectionState.Disconnected) {
                ConnectionStatusSummary(state, onDisconnect)
            }
        }
    }
}

@Composable
private fun EmptyScanState(
    isScanning: Boolean,
    isWifiTab: Boolean,
    scanStatus: String,
    onScan: () -> Unit,
    onRequestPermissions: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                if (isScanning) "Searching nearby…" else "No devices found yet",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                if (isWifiTab) {
                    "Enable Wi‑Fi to see nearby networks."
                } else {
                    "Turn on Bluetooth, grant location permission, and open glasses pairing mode."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
            if (scanStatus.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    scanStatus,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            FilledTonalButton(onClick = onScan) {
                Text("Scan again")
            }
            if (scanStatus.contains("permission", ignoreCase = true) ||
                scanStatus.contains("Missing", ignoreCase = true)
            ) {
                Spacer(modifier = Modifier.height(8.dp))
                Button(onClick = onRequestPermissions) {
                    Text("Grant permissions")
                }
            }
        }
    }
}

@Composable
fun DeviceListItem(
    device: GlassesDevice,
    isConnected: Boolean,
    isMetaGlasses: Boolean = false,
    onClick: () -> Unit
) {
    val name = device.name ?: device.address
    val linkLabel = when (device.linkType) {
        DeviceLinkType.WIFI -> "Wi‑Fi"
        DeviceLinkType.CLASSIC_BT -> "Bluetooth Classic"
        DeviceLinkType.BLE -> "BLE"
    }

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = when {
                isConnected -> MaterialTheme.colorScheme.primaryContainer
                isMetaGlasses -> Color(0xFFE8F5E9)
                else -> MaterialTheme.colorScheme.surface
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when (device.linkType) {
                        DeviceLinkType.WIFI -> Icons.Default.Wifi
                        else -> Icons.Default.Bluetooth
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
                    if (isMetaGlasses) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            "Meta",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF1B5E20),
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (device.isBonded) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            Icons.Default.Star,
                            contentDescription = "Paired",
                            modifier = Modifier.size(14.dp),
                            tint = Color(0xFFF59E0B)
                        )
                    }
                }
                Text(linkLabel, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                Text(device.address, style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                if (device.rssi != 0) {
                    Text("Signal ${device.rssi} dBm", style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                }
            }

            if (isConnected) {
                Text("Connected", color = Color(0xFF16A34A), fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            } else {
                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Color(0xFFCBD5E1))
            }
        }
    }
}

@Composable
fun ConnectionStatusSummary(state: SessionState, onDisconnect: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Status: ${state.bleConnectionState.name}", style = MaterialTheme.typography.labelLarge)
                state.connectedDeviceName?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            TextButton(onClick = onDisconnect) {
                Text("Disconnect", color = Color(0xFFDC2626))
            }
        }
    }
}
