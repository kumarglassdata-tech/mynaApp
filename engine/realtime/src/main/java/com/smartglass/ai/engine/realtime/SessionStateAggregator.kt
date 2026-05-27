package com.smartglass.ai.engine.realtime

import com.smartglass.ai.core.domain.ai.AIResult
import com.smartglass.ai.core.domain.glasses.GlassesConnectionState
import com.smartglass.ai.core.domain.glasses.GlassesDevice
import com.smartglass.ai.core.domain.runtime.EngineState
import com.smartglass.ai.core.domain.runtime.SessionState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Business logic for merging individual engine updates into the global SessionState.
 */
class SessionStateAggregator {

    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    fun updateAiState(current: SessionState, state: EngineState): SessionState {
        return recalculate(addEventLog(current.copy(aiState = state), "AI: ${state.javaClass.simpleName}"))
    }

    fun updateMediaState(current: SessionState, state: EngineState): SessionState {
        return recalculate(addEventLog(current.copy(mediaState = state), "Media: ${state.javaClass.simpleName}"))
    }

    fun updateGlassesState(current: SessionState, state: EngineState): SessionState {
        return recalculate(addEventLog(current.copy(glassesState = state), "Glasses: ${state.javaClass.simpleName}"))
    }

    fun updateMediaMetrics(current: SessionState, fps: Double, emitted: Long, dropped: Long): SessionState {
        return current.copy(mediaFps = fps, framesEmitted = emitted, framesDropped = dropped)
    }

    fun updateAiMetrics(current: SessionState, throughput: Double, latency: Double, skipped: Long, lastResult: AIResult?): SessionState {
        return current.copy(
            aiThroughputFps = throughput,
            aiLatencyMs = latency,
            aiFramesSkipped = skipped,
            lastAiResult = lastResult
        )
    }

    fun updateBleMetrics(
        current: SessionState,
        rssi: Int,
        deviceName: String?,
        connectionState: GlassesConnectionState,
        retryCount: Int,
        services: List<String>,
        discoveredDevices: List<GlassesDevice>,
        scanMessage: String = current.bleScanMessage
    ): SessionState {
        var state = current.copy(
            bleRssi = rssi,
            connectedDeviceName = deviceName,
            bleRetryCount = retryCount,
            discoveredServices = services,
            discoveredDevices = discoveredDevices,
            bleScanMessage = scanMessage
        )
        
        if (current.bleConnectionState != connectionState) {
            state = addEventLog(state.copy(bleConnectionState = connectionState), "BLE: ${connectionState.name}")
        }
        
        return state
    }

    fun updateRealtimeMetrics(
        current: SessionState,
        state: com.smartglass.ai.core.domain.realtime.RealtimeConnectionState,
        roomName: String?,
        rtt: Long
    ): SessionState {
        var updated = current.copy(
            realtimeConnectionState = state,
            roomName = roomName,
            rttMs = rtt
        )
        
        if (current.realtimeConnectionState != state) {
            updated = addEventLog(updated, "Realtime: ${state.name}")
        }
        
        return updated
    }

    fun updateRealtimeState(current: SessionState, state: EngineState): SessionState {
        return recalculate(addEventLog(current.copy(realtimeState = state), "Realtime: ${state.javaClass.simpleName}"))
    }

    private fun addEventLog(state: SessionState, message: String): SessionState {
        val timestamp = timeFormat.format(Date())
        val newLog = "$timestamp $message"
        val updatedLogs = (listOf(newLog) + state.eventLogs).take(50)
        return state.copy(eventLogs = updatedLogs)
    }

    fun recalculate(state: SessionState): SessionState {
        val active = state.aiState !is EngineState.Idle ||
                state.mediaState !is EngineState.Idle ||
                state.glassesState !is EngineState.Idle

        val degraded = state.aiState is EngineState.Failed ||
                state.mediaState is EngineState.Failed ||
                state.glassesState is EngineState.Failed

        return state.copy(
            isSessionActive = active,
            isDegraded = degraded
        )
    }
}
