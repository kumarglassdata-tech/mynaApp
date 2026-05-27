package com.smartglass.ai.core.domain.runtime

import com.smartglass.ai.core.domain.ai.AIResult
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

interface AIProvider : RuntimeEngine {
    val results: SharedFlow<AIResult>
    val metrics: StateFlow<AIMetrics>
}
