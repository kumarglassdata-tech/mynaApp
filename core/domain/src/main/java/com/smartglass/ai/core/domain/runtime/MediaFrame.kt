package com.smartglass.ai.core.domain.runtime

import java.nio.ByteBuffer

/**
 * Represents a single frame of media (video or image) in the pipeline.
 * This contract ensures that AI, Streaming, and Media engines can speak the same language.
 */
data class MediaFrame(
    val timestamp: Long,
    val width: Int,
    val height: Int,
    val rotation: Int,
    val format: FrameFormat,
    val buffer: ByteBuffer,
    val planeStride: Int,
    val pixelStride: Int
)

enum class FrameFormat {
    YUV_420_888,
    RGBA_8888,
    JPEG
}
