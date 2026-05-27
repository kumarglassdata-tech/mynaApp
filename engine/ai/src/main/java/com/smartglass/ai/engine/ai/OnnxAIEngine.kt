package com.smartglass.ai.engine.ai

import android.content.Context
import com.smartglass.ai.core.common.runtime.AppCoroutineScopes
import com.smartglass.ai.core.domain.ai.AIResult
import com.smartglass.ai.core.domain.ai.FramePreprocessor
import com.smartglass.ai.core.domain.logging.LogCategory
import com.smartglass.ai.core.domain.logging.RuntimeLogger
import com.smartglass.ai.core.domain.runtime.AIMetrics
import com.smartglass.ai.core.domain.runtime.AIProvider
import com.smartglass.ai.core.domain.runtime.EngineState
import com.smartglass.ai.core.domain.runtime.MediaProvider
import com.smartglass.ai.core.domain.runtime.RealtimeProvider
import com.smartglass.ai.core.domain.runtime.RuntimeEngine
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.system.measureTimeMillis

@Singleton
class OnnxAIEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val mediaEngine: MediaProvider,
    private val realtimeEngine: RealtimeProvider,
    private val scopes: AppCoroutineScopes,
    private val logger: RuntimeLogger
) : AIProvider {

    private val _state = MutableStateFlow<EngineState>(EngineState.Idle)
    override val state: StateFlow<EngineState> = _state.asStateFlow()

    private val _results = MutableSharedFlow<AIResult>(extraBufferCapacity = 5)
    override val results: SharedFlow<AIResult> = _results.asSharedFlow()

    private val _metrics = MutableStateFlow(AIMetrics())
    override val metrics: StateFlow<AIMetrics> = _metrics.asStateFlow()

    private var inferenceJob: Job? = null
    private var metricsJob: Job? = null
    private var onnxModel: OnnxModel? = null
    private var modelLoaded = false
    private val preprocessor: FramePreprocessor = YuvFramePreprocessor()

    // Metrics
    private var framesConsumed = 0L
    private var framesSkipped = 0L
    private var totalInferenceTimeMs = 0L
    private var totalPreprocessTimeMs = 0L
    private var totalResultsEmitted = 0L
    
    private var lastFpsCalculationTime = 0L
    private var framesSinceLastFps = 0
    private var throughputFps = 0.0
    private var avgLatencyMs = 0.0
    private var avgPreprocessMs = 0.0

    companion object {
        private const val TAG = "OnnxAIEngine"
        private const val INFERENCE_THROTTLE_MS = 100L
        private const val MODEL_PATH = "tiny_model.onnx"
    }

    override suspend fun start() {
        if (_state.value is EngineState.Running) return

        logger.i(LogCategory.AI, TAG, "Starting OnnxAIEngine...")
        _state.value = EngineState.Starting

        // Reset metrics
        framesConsumed = 0
        framesSkipped = 0
        totalInferenceTimeMs = 0
        totalPreprocessTimeMs = 0
        totalResultsEmitted = 0
        lastFpsCalculationTime = System.currentTimeMillis()
        framesSinceLastFps = 0
        throughputFps = 0.0
        avgLatencyMs = 0.0
        avgPreprocessMs = 0.0

        try {
            // Phase 2: Initialize ONNX
            onnxModel = OnnxModel(context, MODEL_PATH, logger)
            // Note: In a real proof, we might skip the actual load if the file doesn't exist
            // but for the skeleton we implement the flow.
            try {
                onnxModel?.load()
                modelLoaded = true
                logger.i(LogCategory.AI, TAG, "ONNX model loaded from assets")
            } catch (e: Exception) {
                modelLoaded = false
                logger.w(LogCategory.AI, TAG, "ONNX asset missing — using on-device frame heuristic analyzer")
            }

            _state.value = EngineState.Running
            logger.i(LogCategory.AI, TAG, "OnnxAIEngine is Running")

            // Start inference pipeline
            var lastInferenceTime = 0L
            inferenceJob = scopes.applicationScope.launch {
                mediaEngine.frames.collect { frame ->
                    framesConsumed++
                    
                    val now = System.currentTimeMillis()
                    if (now - lastInferenceTime >= INFERENCE_THROTTLE_MS) {
                        lastInferenceTime = now
                        processFrameWithModel(frame)
                    } else {
                        framesSkipped++
                    }
                    
                    updateThroughputMetrics(now)
                }
            }

            // Start metrics logging
            metricsJob = scopes.applicationScope.launch {
                while (isActive) {
                    delay(5000)
                    logMetrics()
                }
            }
        } catch (e: Exception) {
            val error = "Failed to start OnnxAIEngine: ${e.message}"
            logger.e(LogCategory.AI, TAG, error, e)
            _state.value = EngineState.Failed(error)
        }
    }

    private suspend fun processFrameWithModel(frame: com.smartglass.ai.core.domain.runtime.MediaFrame) {
        val model = onnxModel
        
        try {
            // Stage 1: Preprocess
            val modelInput = preprocessor.preprocess(frame)
            totalPreprocessTimeMs += modelInput.preprocessingLatencyMs
            
            val result: AIResult
            val inferenceLatency: Long

            if (model != null && modelLoaded) {
                var inferenceOutput = "needs_physician_review" to 0.5f
                inferenceLatency = measureTimeMillis {
                    inferenceOutput = try {
                        model.runInference(modelInput)
                    } catch (e: Exception) {
                        logger.w(LogCategory.AI, TAG, "ONNX inference failed, heuristic fallback")
                        "needs_physician_review" to 0.5f
                    }
                }
                val (label, confidence) = inferenceOutput
                result = AIResult(
                    timestamp = System.currentTimeMillis(),
                    sourceFrameId = frame.timestamp,
                    inferenceMs = inferenceLatency,
                    label = label,
                    confidence = confidence.coerceIn(0f, 1f)
                )
            } else {
                result = FrameHeuristicAnalyzer.analyze(frame)
                inferenceLatency = result.inferenceMs
            }

            totalInferenceTimeMs += inferenceLatency
            totalResultsEmitted++
            
            avgLatencyMs = totalInferenceTimeMs.toDouble() / totalResultsEmitted
            avgPreprocessMs = totalPreprocessTimeMs.toDouble() / totalResultsEmitted
            
            _metrics.value = AIMetrics(
                throughputFps = throughputFps,
                avgLatencyMs = avgLatencyMs,
                framesSkipped = framesSkipped,
                lastResult = result
            )

            _results.tryEmit(result)
            
            // Phase 6C: Publish to realtime stream
            scopes.applicationScope.launch {
                realtimeEngine.publishData("{\"label\":\"${result.label}\", \"confidence\":${result.confidence}}")
            }
            
            if (totalResultsEmitted % 10 == 0L) {
                logger.d(LogCategory.AI, TAG, "AIResult: label=${result.label}, preprocess=${modelInput.preprocessingLatencyMs}ms, inference=${result.inferenceMs}ms")
            }
        } catch (e: Exception) {
            logger.e(LogCategory.AI, TAG, "Pipeline failure", e)
        }
    }

    private fun updateThroughputMetrics(now: Long) {
        framesSinceLastFps++
        if (now - lastFpsCalculationTime >= 1000) {
            val elapsed = now - lastFpsCalculationTime
            throughputFps = framesSinceLastFps * 1000.0 / elapsed
            framesSinceLastFps = 0
            lastFpsCalculationTime = now
        }
    }

    private fun logMetrics() {
        val m = _metrics.value
        logger.i(LogCategory.AI, TAG, "AI Metrics: throughput=${"%.1f".format(m.throughputFps)}fps, latency=${"%.1f".format(m.avgLatencyMs)}ms, skipped=${m.framesSkipped}, total_results=$totalResultsEmitted")
    }

    override suspend fun stop() {
        logger.i(LogCategory.AI, TAG, "Stopping OnnxAIEngine...")
        _state.value = EngineState.Stopping

        inferenceJob?.cancel()
        inferenceJob = null
        
        metricsJob?.cancel()
        metricsJob = null

        onnxModel?.close()
        onnxModel = null

        delay(500)
        _state.value = EngineState.Idle
        logger.i(LogCategory.AI, TAG, "OnnxAIEngine is Idle")
    }
}
