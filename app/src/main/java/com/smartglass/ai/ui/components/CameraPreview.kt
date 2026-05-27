package com.smartglass.ai.ui.components

import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.smartglass.ai.di.CameraPreviewEntryPoint
import com.smartglass.ai.engine.media.CameraPreviewRegistry
import dagger.hilt.android.EntryPointAccessors

@Composable
fun CameraPreview(
    modifier: Modifier = Modifier,
    registry: CameraPreviewRegistry? = null
) {
    val context = LocalContext.current
    val previewRegistry = registry ?: rememberPreviewRegistry(context)

    DisposableEffect(previewRegistry) {
        onDispose { previewRegistry.setSurfaceProvider(null) }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            PreviewView(ctx).apply {
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                scaleType = PreviewView.ScaleType.FILL_CENTER
                previewRegistry.setSurfaceProvider(surfaceProvider)
            }
        },
        update = { view ->
            previewRegistry.setSurfaceProvider(view.surfaceProvider)
        }
    )
}

@Composable
private fun rememberPreviewRegistry(context: android.content.Context): CameraPreviewRegistry {
    return androidx.compose.runtime.remember {
        EntryPointAccessors.fromApplication(
            context.applicationContext,
            CameraPreviewEntryPoint::class.java
        ).cameraPreviewRegistry()
    }
}
