package com.smartglass.ai.engine.realtime

import com.smartglass.ai.core.common.runtime.AppCoroutineScopes
import com.smartglass.ai.core.domain.logging.RuntimeLogger
import com.smartglass.ai.core.domain.runtime.AIProvider
import com.smartglass.ai.core.domain.runtime.GlassesProvider
import com.smartglass.ai.core.domain.runtime.MediaProvider
import com.smartglass.ai.core.domain.runtime.RealtimeProvider
import com.smartglass.ai.core.domain.runtime.RuntimeHost
import com.smartglass.ai.core.domain.runtime.SessionState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

class SessionRuntime @Inject constructor(
    private val scopes: AppCoroutineScopes,
    private val aiEngine: AIProvider,
    private val mediaEngine: MediaProvider,
    private val glassesEngine: GlassesProvider,
    private val realtimeEngine: RealtimeProvider,
    private val coordinator: EngineCoordinator,
    private val aggregator: SessionStateAggregator,
    private val logger: RuntimeLogger
) : RuntimeHost {

    private val mutex = Mutex()
    private val _sessionState = MutableStateFlow(SessionState())

    val sessionState: StateFlow<SessionState>
        get() = _sessionState

    companion object {
        private const val TAG = "SessionRuntime"
    }

    init {
        logger.i(TAG, "Runtime initialized")
        observeEngines()
    }

    private fun observeEngines() {
        scopes.applicationScope.launch {
            // Engine States
            launch {
                glassesEngine.state.collect { state ->
                    _sessionState.update { aggregator.updateGlassesState(it, state) }
                }
            }
            launch {
                mediaEngine.state.collect { state ->
                    _sessionState.update { aggregator.updateMediaState(it, state) }
                }
            }
            launch {
                aiEngine.state.collect { state ->
                    _sessionState.update { aggregator.updateAiState(it, state) }
                }
            }
            launch {
                realtimeEngine.state.collect { state ->
                    _sessionState.update { aggregator.updateRealtimeState(it, state) }
                }
            }

            // Metrics
            launch {
                mediaEngine.metrics.collect { m ->
                    _sessionState.update { aggregator.updateMediaMetrics(it, m.fps, m.emitted, m.dropped) }
                }
            }
            launch {
                aiEngine.metrics.collect { m ->
                    _sessionState.update { aggregator.updateAiMetrics(it, m.throughputFps, m.avgLatencyMs, m.framesSkipped, m.lastResult) }
                }
            }
            launch {
                glassesEngine.connectionState.collect { _ -> updateBleMetrics() }
            }
            launch {
                glassesEngine.rssi.collect { _ -> updateBleMetrics() }
            }
            launch {
                glassesEngine.retryCount.collect { _ -> updateBleMetrics() }
            }
            launch {
                glassesEngine.discoveredServices.collect { _ -> updateBleMetrics() }
            }
            launch {
                glassesEngine.discoveredDevices.collect { _ -> updateBleMetrics() }
            }
            launch {
                glassesEngine.scanDiagnostic.collect { _ -> updateBleMetrics() }
            }
            launch {
                realtimeEngine.connectionState.collect { _ -> updateRealtimeMetrics() }
            }
            launch {
                realtimeEngine.rttMs.collect { _ -> updateRealtimeMetrics() }
            }
        }
    }

    private fun updateBleMetrics() {
        _sessionState.update { 
            aggregator.updateBleMetrics(
                it,
                glassesEngine.rssi.value,
                glassesEngine.deviceName.value,
                glassesEngine.connectionState.value,
                glassesEngine.retryCount.value,
                glassesEngine.discoveredServices.value,
                glassesEngine.discoveredDevices.value,
                glassesEngine.scanDiagnostic.value
            )
        }
    }

    private fun updateRealtimeMetrics() {
        _sessionState.update {
            aggregator.updateRealtimeMetrics(
                it,
                realtimeEngine.connectionState.value,
                realtimeEngine.roomName.value,
                realtimeEngine.rttMs.value
            )
        }
    }

    override fun startRuntime() {
        scopes.applicationScope.launch {
            mutex.withLock {
                if (_sessionState.value.isSessionActive && !_sessionState.value.isDegraded) {
                    logger.d(TAG, "Runtime already active and healthy, skipping start")
                    return@withLock
                }

                logger.i(TAG, "Starting runtime...")
                logger.d(TAG, "Starting Glasses...")
                launch { glassesEngine.start() }

                if (!coordinator.waitUntilRunning(glassesEngine)) {
                    logger.e(TAG, "Glasses failed to start. Aborting chain.")
                    return@withLock
                }

                logger.d(TAG, "Starting Media...")
                launch { mediaEngine.start() }

                if (!coordinator.waitUntilRunning(mediaEngine)) {
                    logger.e(TAG, "Media failed to start. Aborting chain.")
                    return@withLock
                }

                logger.d(TAG, "Starting AI...")
                launch { aiEngine.start() }
                
                if (!coordinator.waitUntilRunning(aiEngine)) {
                    logger.e(TAG, "AI failed to start. Aborting chain.")
                    return@withLock
                }

                logger.d(TAG, "Starting Realtime...")
                launch { realtimeEngine.start() }
            }
        }
    }

    override fun stopRuntime() {
        scopes.applicationScope.launch {
            mutex.withLock {
                logger.i(TAG, "Stopping runtime...")
                coordinator.stopWithTimeout(realtimeEngine)
                coordinator.stopWithTimeout(aiEngine)
                coordinator.stopWithTimeout(mediaEngine)
                coordinator.stopWithTimeout(glassesEngine)
                logger.i(TAG, "Runtime stop chain completed")
            }
        }
    }
}
