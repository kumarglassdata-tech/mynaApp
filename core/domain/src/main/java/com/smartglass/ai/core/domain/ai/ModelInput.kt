package com.smartglass.ai.core.domain.ai

import java.nio.FloatBuffer

/**
 * Encapsulates the input data for an AI model.
 */
data class ModelInput(
    val buffer: FloatBuffer,
    val shape: LongArray,
    val preprocessingLatencyMs: Long
)
