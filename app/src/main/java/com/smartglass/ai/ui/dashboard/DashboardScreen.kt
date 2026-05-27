package com.smartglass.ai.ui.dashboard

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.smartglass.ai.core.domain.runtime.EngineState
import com.smartglass.ai.core.domain.runtime.SessionState

@Composable
fun DashboardScreen(
    state: SessionState,
    onStartRuntime: () -> Unit,
    onStopRuntime: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Dashboard", "Analytics", "Stats", "Reports")

    Column(modifier = modifier.fillMaxSize()) {
        // Tab row matching the "FOP" detail design
        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 16.dp,
            containerColor = MaterialTheme.colorScheme.surface,
            divider = {}
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = { Text(title) }
                )
            }
        }

        when (selectedTab) {
            0 -> MainDashboardContent(state, onStartRuntime, onStopRuntime)
            else -> PlaceholderContent(tabs[selectedTab])
        }
    }
}

@Composable
private fun MainDashboardContent(
    state: SessionState,
    onStartRuntime: () -> Unit,
    onStopRuntime: () -> Unit
) {
    val scrollState = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SessionOverviewCard(state)

        EngineStatusCard(
            title = "Glasses Engine",
            state = state.glassesState,
            icon = Icons.Default.Bluetooth,
            metrics = listOf(
                "Device" to (state.connectedDeviceName ?: "None"),
                "RSSI" to "${state.bleRssi} dBm"
            )
        )

        EngineStatusCard(
            title = "Media Engine",
            state = state.mediaState,
            icon = Icons.Default.CameraAlt,
            metrics = listOf(
                "FPS" to "%.1f".format(state.mediaFps),
                "Emitted" to state.framesEmitted.toString(),
                "Dropped" to state.framesDropped.toString()
            )
        )

        EngineStatusCard(
            title = "AI Engine",
            state = state.aiState,
            icon = Icons.Default.Psychology,
            metrics = listOf(
                "Throughput" to "%.1f fps".format(state.aiThroughputFps),
                "Latency" to "%.0f ms".format(state.aiLatencyMs),
                "Skipped" to state.aiFramesSkipped.toString()
            )
        )

        if (state.lastAiResult != null) {
            AIResultCard(state.lastAiResult!!)
        }

        Spacer(modifier = Modifier.height(24.dp))
        ControlPanel(isActive = state.isSessionActive, onStart = onStartRuntime, onStop = onStopRuntime)
    }
}

@Composable
private fun PlaceholderContent(title: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text = "$title View coming soon", style = MaterialTheme.typography.bodyLarge, color = Color.Gray)
    }
}

@Composable
private fun SessionOverviewCard(state: SessionState) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (state.isDegraded) MaterialTheme.colorScheme.errorContainer 
                            else if (state.isSessionActive) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (state.isDegraded) Icons.Default.Warning 
                             else if (state.isSessionActive) Icons.Default.CheckCircle 
                             else Icons.Default.Info,
                contentDescription = null,
                tint = if (state.isDegraded) MaterialTheme.colorScheme.error 
                       else if (state.isSessionActive) MaterialTheme.colorScheme.primary 
                       else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(
                    text = if (state.isDegraded) "Session Degraded" 
                           else if (state.isSessionActive) "Session Active" 
                           else "Session Idle",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (state.isSessionActive) "Runtime is orchestrating hardware" else "Ready to start",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
private fun EngineStatusCard(
    title: String,
    state: EngineState,
    icon: ImageVector,
    metrics: List<Pair<String, String>>
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.weight(1f))
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = getStatusColor(state).copy(alpha = 0.2f)
                ) {
                    Text(
                        text = state.toString().substringBefore("@"),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = getStatusColor(state)
                    )
                }
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), thickness = 0.5.dp)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                metrics.forEach { (label, value) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun AIResultCard(result: com.smartglass.ai.core.domain.ai.AIResult) {
    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = "Latest Inference", style = MaterialTheme.typography.labelMedium)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                Text(text = result.label, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
                Text(text = "${(result.confidence * 100).toInt()}%", style = MaterialTheme.typography.titleLarge)
            }
        }
    }
}

@Composable
private fun ControlPanel(isActive: Boolean, onStart: () -> Unit, onStop: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!isActive) {
            Button(onClick = onStart, modifier = Modifier.weight(1f).height(56.dp), shape = MaterialTheme.shapes.medium) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Start Runtime")
            }
        } else {
            Button(onClick = onStop, modifier = Modifier.weight(1f).height(56.dp), shape = MaterialTheme.shapes.medium, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) {
                Icon(Icons.Default.Stop, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Stop Runtime")
            }
        }
    }
}

@Composable
private fun getStatusColor(state: EngineState): Color {
    return when (state) {
        is EngineState.Idle -> Color.Gray
        is EngineState.Starting -> Color.Cyan
        is EngineState.Running -> Color.Green
        is EngineState.Stopping -> Color.Yellow
        is EngineState.Failed -> Color.Red
    }
}
