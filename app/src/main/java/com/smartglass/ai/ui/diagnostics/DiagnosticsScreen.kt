package com.smartglass.ai.ui.diagnostics

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartglass.ai.core.domain.runtime.SessionState

@Composable
fun DiagnosticsScreen(
    state: SessionState,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "System Diagnostics",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )

        // --- Health Stats Snapshot ---
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = "Real-time Metrics", style = MaterialTheme.typography.titleMedium)
                DiagnosticRow("Camera FPS", "%.1f".format(state.mediaFps))
                DiagnosticRow("AI Throughput", "%.1f".format(state.aiThroughputFps))
                DiagnosticRow("Inference Latency", "%.0f ms".format(state.aiLatencyMs))
                DiagnosticRow("Realtime RTT", "${state.rttMs} ms")
                DiagnosticRow("BLE RSSI", "${state.bleRssi} dBm")
            }
        }

        // --- Console Logs ---
        Text(text = "Runtime Events", style = MaterialTheme.typography.titleLarge)
        
        Surface(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            color = Color.Black,
            shape = MaterialTheme.shapes.medium
        ) {
            LazyColumn(
                modifier = Modifier.padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (state.eventLogs.isEmpty()) {
                    item {
                        Text(
                            text = "> Waiting for events...",
                            color = Color.Gray,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp
                        )
                    }
                }
                items(state.eventLogs) { log ->
                    Text(
                        text = "> $log",
                        color = when {
                            log.contains("Failed") || log.contains("Error") -> Color.Red
                            log.contains("WARN") || log.contains("Retry") -> Color.Yellow
                            else -> Color.Green
                        },
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp
                    )
                }
            }
        }
        
        Button(
            onClick = { /* Export */ },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Export Logs")
        }
    }
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
        Text(text = value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
    }
}
