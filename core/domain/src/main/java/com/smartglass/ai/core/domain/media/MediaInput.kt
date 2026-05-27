package com.smartglass.ai.core.domain.media

/**
 * Sealed class representing multimodal input for the AI engines.
 */
sealed class MediaInput {
    data class VideoFrame(
        val bytes: ByteArray,
        val width: Int,
        val height: Int,
        val rotation: Int,
        val timestamp: Long
    ) : MediaInput()

    data class AudioChunk(
        val pcm: ShortArray,
        val timestamp: Long
    ) : MediaInput()
    
    data class UserPrompt(
        val text: String,
        val timestamp: Long
    ) : MediaInput()
}
