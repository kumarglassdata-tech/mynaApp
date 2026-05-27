package com.smartglass.ai.core.domain.runtime

sealed interface EngineState {

    data object Idle : EngineState

    data object Starting : EngineState

    data object Running : EngineState

    data object Stopping : EngineState

    data class Failed(
        val reason: String? = null
    ) : EngineState
}