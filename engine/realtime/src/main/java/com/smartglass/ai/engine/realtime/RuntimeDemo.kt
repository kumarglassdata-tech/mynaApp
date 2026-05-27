package com.smartglass.ai.engine.realtime

import com.smartglass.ai.core.common.runtime.AppCoroutineScopes
import com.smartglass.ai.core.common.runtime.DefaultDispatcherProvider
import com.smartglass.ai.core.domain.ai.AIResult
import com.smartglass.ai.core.domain.logging.LogCategory
import com.smartglass.ai.core.domain.logging.LogLevel
import com.smartglass.ai.core.domain.logging.RuntimeLogger
import com.smartglass.ai.core.domain.realtime.RealtimeConnectionState
import com.smartglass.ai.core.domain.runtime.*
import com.smartglass.ai.engine.ai.OnnxAIEngine
import com.smartglass.ai.engine.glasses.FakeGlassesEngine
import com.smartglass.ai.engine.media.FakeMediaEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.runBlocking

class ConsoleLogger : RuntimeLogger {
    override fun log(category: LogCategory, level: LogLevel, tag: String, message: String, throwable: Throwable?) {
        println("${level.name}/[${category.name}]/$tag: $message")
    }
}

class MockAIEngine : AIProvider {
    private val _state = MutableStateFlow<EngineState>(EngineState.Idle)
    override val state: StateFlow<EngineState> = _state
    
    private val _results = MutableSharedFlow<AIResult>()
    override val results: SharedFlow<AIResult> = _results.asSharedFlow()
    
    private val _metrics = MutableStateFlow(AIMetrics())
    override val metrics: StateFlow<AIMetrics> = _metrics.asStateFlow()

    override suspend fun start() {
        _state.value = EngineState.Starting
        delay(500)
        _state.value = EngineState.Running
    }
    override suspend fun stop() { _state.value = EngineState.Idle }
}

class MockRealtimeEngine : RealtimeProvider {
    private val _state = MutableStateFlow<EngineState>(EngineState.Idle)
    override val state: StateFlow<EngineState> = _state
    
    private val _connectionState = MutableStateFlow(RealtimeConnectionState.Disconnected)
    override val connectionState: StateFlow<RealtimeConnectionState> = _connectionState.asStateFlow()
    
    private val _roomName = MutableStateFlow<String?>(null)
    override val roomName: StateFlow<String?> = _roomName.asStateFlow()
    
    private val _rttMs = MutableStateFlow(0L)
    override val rttMs: StateFlow<Long> = _rttMs.asStateFlow()

    override suspend fun publishData(data: String) {
        println("MOCK_RT: Publishing -> $data")
    }

    override suspend fun start() {
        _state.value = EngineState.Starting
        delay(500)
        _state.value = EngineState.Running
    }
    override suspend fun stop() { _state.value = EngineState.Idle }
}

fun main() = runBlocking {
    val dispatchers = DefaultDispatcherProvider()
    val scopes = AppCoroutineScopes(dispatchers)
    val logger = ConsoleLogger()

    val glassesEngine = FakeGlassesEngine()
    val mediaEngine = FakeMediaEngine()
    val realtimeEngine = MockRealtimeEngine()
    // Mock for demo
    val aiEngine = MockAIEngine()
    val coordinator = EngineCoordinator(logger)
    val aggregator = SessionStateAggregator()

    val runtime = SessionRuntime(
        scopes = scopes,
        aiEngine = aiEngine,
        mediaEngine = mediaEngine,
        glassesEngine = glassesEngine,
        realtimeEngine = realtimeEngine,
        coordinator = coordinator,
        aggregator = aggregator,
        logger = logger
    )

    println("--- Starting Orchestration Demo ---")
    runtime.startRuntime()

    repeat(15) { i ->
        val state = runtime.sessionState.value
        println("T+${i}s | Session: ${state.isSessionActive} | Glasses: ${state.glassesState} | Media: ${state.mediaState} | AI: ${state.aiState} | RT: ${state.realtimeState}")
        delay(1000)
    }
    println("--- Demo Finished ---")
}
