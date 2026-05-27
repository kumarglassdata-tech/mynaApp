package com.smartglass.ai.engine.media

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.lifecycle.LifecycleOwner
import com.smartglass.ai.core.domain.logging.LogCategory
import com.smartglass.ai.core.domain.logging.RuntimeLogger
import com.smartglass.ai.core.domain.media.MediaInput
import com.smartglass.ai.core.domain.runtime.EngineState
import com.smartglass.ai.core.domain.runtime.MediaFrame
import com.smartglass.ai.core.domain.runtime.MediaMetrics
import com.smartglass.ai.core.domain.runtime.MediaProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.guava.await
import java.nio.ByteBuffer
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StreamingMediaEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val previewRegistry: CameraPreviewRegistry,
    private val logger: RuntimeLogger
) : MediaProvider {

    private val _state = MutableStateFlow<EngineState>(EngineState.Idle)
    override val state: StateFlow<EngineState> = _state.asStateFlow()

    private val _frames = MutableSharedFlow<MediaFrame>(extraBufferCapacity = 1)
    override val frames: SharedFlow<MediaFrame> = _frames.asSharedFlow()

    private val _mediaStream = MutableSharedFlow<MediaInput>(extraBufferCapacity = 10)
    override val mediaStream: SharedFlow<MediaInput> = _mediaStream.asSharedFlow()

    private val _metrics = MutableStateFlow(MediaMetrics())
    override val metrics: StateFlow<MediaMetrics> = _metrics.asStateFlow()

    private var cameraProvider: ProcessCameraProvider? = null
    private var lifecycleOwner: LifecycleOwner? = null
    
    private var preview: Preview? = null
    private var imageAnalysis: ImageAnalysis? = null
    private var cameraExecutor: ExecutorService? = null
    private var audioRecord: AudioRecord? = null
    private var audioJob: Job? = null
    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    companion object {
        private const val TAG = "StreamingMediaEngine"
        private const val SAMPLE_RATE = 16000
        private const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
        private const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT
    }

    fun bindToLifecycle(owner: LifecycleOwner) {
        this.lifecycleOwner = owner
    }

    override suspend fun start() {
        val owner = lifecycleOwner
        if (owner == null) {
            val error = "LifecycleOwner not bound to StreamingMediaEngine"
            logger.e(LogCategory.Media, TAG, error)
            _state.value = EngineState.Failed(error)
            return
        }

        logger.i(LogCategory.Media, TAG, "Starting StreamingMediaEngine...")
        _state.value = EngineState.Starting

        try {
            cameraExecutor = Executors.newSingleThreadExecutor()
            withContext(Dispatchers.Main) {
                cameraProvider = ProcessCameraProvider.getInstance(context).await()
                bindCameraUseCases(owner)
            }
            startAudioCapture()
            _state.value = EngineState.Running
            logger.i(LogCategory.Media, TAG, "StreamingMediaEngine is Running")
        } catch (e: Exception) {
            val error = "Failed to start streaming media: ${e.message}"
            logger.e(LogCategory.Media, TAG, error, e)
            _state.value = EngineState.Failed(error)
        }
    }

    private fun bindCameraUseCases(owner: LifecycleOwner) {
        val provider = cameraProvider ?: return
        val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

        preview = Preview.Builder().build()
        previewRegistry.surfaceProvider.value?.let { preview?.setSurfaceProvider(it) }

        imageAnalysis = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()

        val executor = cameraExecutor ?: return
        imageAnalysis?.setAnalyzer(executor) { imageProxy ->
            processVideoFrame(imageProxy)
        }

        provider.unbindAll()
        provider.bindToLifecycle(owner, cameraSelector, preview, imageAnalysis)
    }

    private fun processVideoFrame(image: ImageProxy) {
        try {
            val plane = image.planes[0]
            val buffer = plane.buffer
            val bytes = ByteArray(buffer.remaining())
            buffer.get(bytes)

            _mediaStream.tryEmit(
                MediaInput.VideoFrame(
                    bytes = bytes,
                    width = image.width,
                    height = image.height,
                    rotation = image.imageInfo.rotationDegrees,
                    timestamp = System.currentTimeMillis()
                )
            )
        } finally {
            image.close()
        }
    }

    @SuppressLint("MissingPermission")
    private fun startAudioCapture() {
        val minBufferSize = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL_CONFIG, AUDIO_FORMAT)
        audioRecord = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            SAMPLE_RATE,
            CHANNEL_CONFIG,
            AUDIO_FORMAT,
            minBufferSize
        )

        audioRecord?.startRecording()
        audioJob = engineScope.launch {
            val buffer = ShortArray(minBufferSize / 2)
            while (isActive) {
                val read = audioRecord?.read(buffer, 0, buffer.size) ?: -1
                if (read > 0) {
                    _mediaStream.emit(
                        MediaInput.AudioChunk(
                            pcm = buffer.copyOf(read),
                            timestamp = System.currentTimeMillis()
                        )
                    )
                }
            }
        }
    }

    override suspend fun stop() {
        logger.i(LogCategory.Media, TAG, "Stopping StreamingMediaEngine...")
        _state.value = EngineState.Stopping
        
        audioJob?.cancel()
        audioRecord?.stop()
        audioRecord?.release()
        audioRecord = null

        withContext(Dispatchers.Main) {
            cameraProvider?.unbindAll()
            cameraProvider = null
        }
        cameraExecutor?.shutdown()
        
        _state.value = EngineState.Idle
    }
}
