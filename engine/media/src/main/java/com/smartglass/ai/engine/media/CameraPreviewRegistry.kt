package com.smartglass.ai.engine.media

import androidx.camera.core.Preview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Holds the CameraX preview surface provider set by Compose UI.
 * Analysis frames run in the service; preview surface is optional UI attachment.
 */
@Singleton
class CameraPreviewRegistry @Inject constructor() {
    private val _surfaceProvider = MutableStateFlow<Preview.SurfaceProvider?>(null)
    val surfaceProvider: StateFlow<Preview.SurfaceProvider?> = _surfaceProvider.asStateFlow()

    fun setSurfaceProvider(provider: Preview.SurfaceProvider?) {
        _surfaceProvider.value = provider
    }
}
