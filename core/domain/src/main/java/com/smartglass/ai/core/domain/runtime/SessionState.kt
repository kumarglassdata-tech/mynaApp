package com.smartglass.ai.core.domain.runtime

import com.smartglass.ai.core.domain.ai.AIResult
import com.smartglass.ai.core.domain.glasses.GlassesConnectionState
import com.smartglass.ai.core.domain.glasses.GlassesDevice

/**
 * Global state of the smart glass session, including engine statuses and performance metrics.
 */
data class SessionState(
    val isSessionActive: Boolean = false,
    val isDegraded: Boolean = false,
    
    // Engine States
    val glassesState: EngineState = EngineState.Idle,
    val mediaState: EngineState = EngineState.Idle,
    val aiState: EngineState = EngineState.Idle,
    val realtimeState: EngineState = EngineState.Idle,

    // Metrics
    val mediaFps: Double = 0.0,
    val framesEmitted: Long = 0,
    val framesDropped: Long = 0,
    
    val aiThroughputFps: Double = 0.0,
    val aiLatencyMs: Double = 0.0,
    val aiFramesSkipped: Long = 0,
    val lastAiResult: AIResult? = null,
    
    // BLE Metrics
    val bleRssi: Int = 0,
    val connectedDeviceName: String? = null,
    val bleConnectionState: GlassesConnectionState = GlassesConnectionState.Disconnected,
    val bleRetryCount: Int = 0,
    val bleMaxRetries: Int = 3,
    val discoveredServices: List<String> = emptyList(),
    val discoveredDevices: List<GlassesDevice> = emptyList(),
    val bleScanMessage: String = "",

    // Realtime Metrics
    val realtimeConnectionState: com.smartglass.ai.core.domain.realtime.RealtimeConnectionState = com.smartglass.ai.core.domain.realtime.RealtimeConnectionState.Disconnected,
    val roomName: String? = null,
    val rttMs: Long = 0,
    
    // Event Logs for Diagnostics
    val eventLogs: List<String> = emptyList()
)
