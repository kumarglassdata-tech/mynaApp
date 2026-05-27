package com.smartglass.ai.core.domain.runtime

import com.smartglass.ai.core.domain.ai.AIResult

data class MediaMetrics(
    val fps: Double = 0.0,
    val emitted: Long = 0,
    val dropped: Long = 0
)

data class AIMetrics(
    val throughputFps: Double = 0.0,
    val avgLatencyMs: Double = 0.0,
    val framesSkipped: Long = 0,
    val lastResult: AIResult? = null
)
