package com.smartglass.ai.engine.media

import android.content.Context
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.smartglass.ai.core.domain.logging.LogCategory
import com.smartglass.ai.core.domain.logging.RuntimeLogger
import com.smartglass.ai.core.domain.media.MediaInput
import com.smartglass.ai.core.domain.runtime.EngineState
import com.smartglass.ai.core.domain.runtime.FrameFormat
import com.smartglass.ai.core.domain.runtime.MediaFrame
import com.smartglass.ai.core.domain.runtime.MediaMetrics
import com.smartglass.ai.core.domain.runtime.MediaProvider
import com.smartglass.ai.core.domain.runtime.RuntimeEngine
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CameraMediaEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val previewRegistry: CameraPreviewRegistry,
    private val logger: RuntimeLogger
) : MediaProvider {

    private val _state = MutableStateFlow<EngineState>(EngineState.Idle)
    override val state: StateFlow<EngineState> = _state.asStateFlow()

    private val _frames = MutableSharedFlow<MediaFrame>(extraBufferCapacity = 1)
    override val frames: SharedFlow<MediaFrame> = _frames.asSharedFlow()

    private val _mediaStream = MutableSharedFlow<MediaInput>(extraBufferCapacity = 1)
    override val mediaStream: SharedFlow<MediaInput> = _mediaStream.asSharedFlow()

    private val _metrics = MutableStateFlow(MediaMetrics())
    override val metrics: StateFlow<MediaMetrics> = _metrics.asStateFlow()

    private var cameraProvider: ProcessCameraProvider? = null
    private var lifecycleOwner: LifecycleOwner? = null
    
    private var preview: Preview? = null
    private var imageAnalysis: ImageAnalysis? = null
    private var cameraExecutor: ExecutorService? = null
    
    // Metrics (Batch 3A)
    private var framesEmitted = 0L
    private var framesDropped = 0L
    private var lastFpsCalculationTime = 0L
    private var framesSinceLastFps = 0
    private var currentFps = 0.0
    private var metricsJob: Job? = null

    companion object {
        private const val TAG = "CameraMediaEngine"
    }

    /**
     * Initializes CameraX and binds to the provided lifecycle.
     * Must be called before [start] if used within a LifecycleService.
     */
    fun bindToLifecycle(owner: LifecycleOwner) {
        this.lifecycleOwner = owner
    }

    override suspend fun start() {
        val owner = lifecycleOwner
        if (owner == null) {
            val error = "LifecycleOwner not bound to CameraMediaEngine"
            logger.e(LogCategory.Media, TAG, error)
            _state.value = EngineState.Failed(error)
            return
        }

        if (_state.value is EngineState.Running) {
            logger.d(LogCategory.Media, TAG, "Already running")
            return
        }

        logger.i(LogCategory.Media, TAG, "Starting CameraMediaEngine...")
        _state.value = EngineState.Starting

        // Reset metrics
        framesEmitted = 0
        framesDropped = 0
        lastFpsCalculationTime = System.currentTimeMillis()
        framesSinceLastFps = 0

        try {
            cameraExecutor = Executors.newSingleThreadExecutor()
            withContext(Dispatchers.Main) {
                logger.d(LogCategory.Media, TAG, "Acquiring camera provider...")
                cameraProvider = ProcessCameraProvider.getInstance(context).await()
                logger.d(LogCategory.Media, TAG, "Camera provider ready")
                
                bindCameraUseCases(owner)
                
                // Start metrics logging loop
                metricsJob = owner.lifecycle.let {
                    // Use a simple launch on the provided owner's scope or similar
                    // For now, we'll use the main dispatcher with a delay
                    withContext(Dispatchers.Default) {
                        launch {
                            while (isActive) {
                                delay(5000)
                                logMetrics()
                            }
                        }
                    }
                }
            }
            _state.value = EngineState.Running
            logger.i(LogCategory.Media, TAG, "CameraMediaEngine is Running")
        } catch (e: Exception) {
            val error = "Failed to initialize CameraX: ${e.message}"
            logger.e(LogCategory.Media, TAG, error, e)
            _state.value = EngineState.Failed(error)
        }
    }

    private fun logMetrics() {
        val currentMetrics = MediaMetrics(
            fps = currentFps,
            emitted = framesEmitted,
            dropped = framesDropped
        )
        _metrics.value = currentMetrics
        logger.i(LogCategory.Media, TAG, "Metrics: fps=${"%.1f".format(currentMetrics.fps)}, emitted=${currentMetrics.emitted}, dropped=${currentMetrics.dropped}")
    }

    private fun bindCameraUseCases(owner: LifecycleOwner) {
        val provider = cameraProvider ?: return
        
        val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

        preview = Preview.Builder().build()
        previewRegistry.surfaceProvider.value?.let { provider ->
            preview?.setSurfaceProvider(provider)
            logger.d(LogCategory.Media, TAG, "Camera preview surface attached")
        }

        // Stage 2.5: ImageAnalysis
        imageAnalysis = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()

        val executor = cameraExecutor ?: return
        imageAnalysis?.setAnalyzer(executor) { imageProxy ->
            processImageProxy(imageProxy)
        }

        try {
            provider.unbindAll()
            provider.bindToLifecycle(
                owner,
                cameraSelector,
                preview,
                imageAnalysis
            )
            logger.d(LogCategory.Media, TAG, "CameraX use cases bound (Analysis + Preview)")
        } catch (e: Exception) {
            logger.e(LogCategory.Media, TAG, "Use case binding failed", e)
            throw e
        }
    }

    private fun processImageProxy(image: ImageProxy) {
        try {
            // Calculate FPS
            val now = System.currentTimeMillis()
            framesSinceLastFps++
            if (now - lastFpsCalculationTime >= 1000) {
                currentFps = framesSinceLastFps * 1000.0 / (now - lastFpsCalculationTime)
                framesSinceLastFps = 0
                lastFpsCalculationTime = now
            }

            // Stage 3: Extract metadata and emit REAL frames
            val plane = image.planes[0]
            val buffer = plane.buffer
            
            // We must copy the buffer because image.close() will invalidate it
            val copy = ByteBuffer.allocateDirect(buffer.remaining())
            copy.put(buffer)
            copy.flip()

            val frame = MediaFrame(
                timestamp = image.imageInfo.timestamp,
                width = image.width,
                height = image.height,
                rotation = image.imageInfo.rotationDegrees,
                format = FrameFormat.YUV_420_888,
                buffer = copy,
                planeStride = plane.rowStride,
                pixelStride = plane.pixelStride
            )
            
            val success = _frames.tryEmit(frame)
            if (success) {
                framesEmitted++
            } else {
                framesDropped++
            }
        } catch (e: Exception) {
            logger.e(LogCategory.Media, TAG, "Frame processing failed", e)
        } finally {
            image.close()
        }
    }

    override suspend fun stop() {
        logger.i(LogCategory.Media, TAG, "Stopping CameraMediaEngine...")
        _state.value = EngineState.Stopping
        
        metricsJob?.cancel()
        metricsJob = null

        withContext(Dispatchers.Main) {
            cameraProvider?.unbindAll()
            cameraProvider = null
            preview = null
            imageAnalysis = null
        }
        
        cameraExecutor?.shutdown()
        cameraExecutor = null
        
        _state.value = EngineState.Idle
        logger.i(LogCategory.Media, TAG, "CameraMediaEngine is Idle")
    }
}
