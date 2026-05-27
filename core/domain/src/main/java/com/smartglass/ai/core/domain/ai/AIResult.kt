package com.smartglass.ai.core.domain.ai

/**
 * Represents the output of an AI inference operation.
 */
data class AIResult(
    val timestamp: Long,
    val sourceFrameId: Long,
    val inferenceMs: Long,
    val label: String,
    val confidence: Float
)
