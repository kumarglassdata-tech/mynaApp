package com.smartglass.ai.di

import com.smartglass.ai.engine.media.CameraPreviewRegistry
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface CameraPreviewEntryPoint {
    fun cameraPreviewRegistry(): CameraPreviewRegistry
}
