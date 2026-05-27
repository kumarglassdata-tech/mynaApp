package com.smartglass.ai.ui.devices

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartglass.ai.core.domain.glasses.GlassesConnectionState
import com.smartglass.ai.core.domain.runtime.EngineState
import com.smartglass.ai.core.domain.runtime.SessionState
import com.smartglass.ai.ui.components.CameraPreview

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceControlScreen(
    deviceId: String,
    state: SessionState,
    onStartRuntime: () -> Unit,
    onStopRuntime: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val device = state.discoveredDevices.find { it.address == deviceId }
    val displayName = device?.name ?: state.connectedDeviceName ?: deviceId
    val isBleConnected = state.bleConnectionState == GlassesConnectionState.Connected
    val isConnecting = state.bleConnectionState == GlassesConnectionState.Connecting ||
        state.bleConnectionState == GlassesConnectionState.Reconnecting

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(displayName, fontWeight = FontWeight.Bold, maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(
                            when (state.bleConnectionState) {
                                GlassesConnectionState.Connected -> Color(0xFF4CAF50)
                                GlassesConnectionState.Connecting,
                                GlassesConnectionState.Reconnecting,
                                GlassesConnectionState.Scanning -> Color(0xFFFFC107)
                                GlassesConnectionState.Failed -> Color.Red
                                else -> Color.Gray
                            }
                        )
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "BLE: ${state.bleConnectionState.name}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.weight(1f))
                if (state.bleRssi != 0) {
                    Text("${state.bleRssi} dBm", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                }
            }

            if (state.isSessionActive || state.mediaState is EngineState.Running) {
                CameraPreview(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clip(RoundedCornerShape(16.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFFF5F5F5)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(64.dp), tint = Color.LightGray)
                        Text("Connect to start camera + AI", color = Color.Gray, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            state.lastAiResult?.let { ai ->
                val confidenceColor = when {
                    ai.confidence >= 0.8f -> Color(0xFF4CAF50)
                    ai.confidence >= 0.55f -> Color(0xFFFFC107)
                    else -> Color(0xFFF44336)
                }
                Card(colors = CardDefaults.cardColors(containerColor = confidenceColor.copy(alpha = 0.12f))) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("AI triage", fontWeight = FontWeight.Bold)
                        Text(ai.label.replace('_', ' '), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "Confidence ${"%.0f".format(ai.confidence * 100)}%",
                            color = confidenceColor,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (state.discoveredServices.isNotEmpty()) {
                Text("GATT services", fontWeight = FontWeight.Bold)
                state.discoveredServices.take(6).forEach { uuid ->
                    Text(uuid, style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                ControlToggle(
                    title = "Camera",
                    icon = Icons.Default.CameraAlt,
                    isActive = state.mediaState is EngineState.Running,
                    modifier = Modifier.weight(1f)
                )
                ControlToggle(
                    title = "BLE",
                    icon = Icons.Default.Bluetooth,
                    isActive = isBleConnected,
                    modifier = Modifier.weight(1f)
                )
                ControlToggle(
                    title = "AI",
                    icon = Icons.Default.Psychology,
                    isActive = state.aiState is EngineState.Running,
                    modifier = Modifier.weight(1f)
                )
            }

            Button(
                onClick = {
                    if (state.isSessionActive || isBleConnected) onStopRuntime() else onStartRuntime()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(12.dp),
                enabled = !isConnecting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (state.isSessionActive || isBleConnected) Color.Red
                    else MaterialTheme.colorScheme.primary
                )
            ) {
                Text(
                    text = when {
                        isConnecting -> "Connecting..."
                        state.isSessionActive || isBleConnected -> "Disconnect"
                        else -> "Connect & Start Session"
                    },
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }
        }
    }
}

@Composable
fun ControlToggle(
    title: String,
    icon: ImageVector,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isActive) MaterialTheme.colorScheme.primaryContainer else Color(0xFFF8F8F8)
        ),
        modifier = modifier.height(90.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (isActive) MaterialTheme.colorScheme.primary else Color.Gray,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(title, style = MaterialTheme.typography.labelSmall, color = Color.Gray)
            Text(
                text = if (isActive) "ON" else "OFF",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (isActive) MaterialTheme.colorScheme.primary else Color.Gray
            )
        }
    }
}
