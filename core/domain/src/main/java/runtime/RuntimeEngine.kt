package com.smartglass.ai.core.domain.runtime

import kotlinx.coroutines.flow.StateFlow

interface RuntimeEngine {

    val state: StateFlow<EngineState>

    suspend fun start()

    suspend fun stop()
}