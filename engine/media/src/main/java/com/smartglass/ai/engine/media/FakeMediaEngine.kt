package com.smartglass.ai.engine.media

import com.smartglass.ai.core.domain.runtime.EngineState
import com.smartglass.ai.core.domain.runtime.MediaFrame
import com.smartglass.ai.core.domain.runtime.MediaMetrics
import com.smartglass.ai.core.domain.runtime.MediaProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

class FakeMediaEngine : MediaProvider {
    private val _state = MutableStateFlow<EngineState>(EngineState.Idle)
    override val state: StateFlow<EngineState> = _state

    private val _frames = MutableSharedFlow<MediaFrame>()
    override val frames: SharedFlow<MediaFrame> = _frames.asSharedFlow()

    private val _metrics = MutableStateFlow(MediaMetrics())
    override val metrics: StateFlow<MediaMetrics> = _metrics.asStateFlow()

    override suspend fun start() {
        _state.value = EngineState.Starting
        delay(1000)
        _state.value = EngineState.Running
    }

    override suspend fun stop() {
        _state.value = EngineState.Stopping
        delay(500)
        _state.value = EngineState.Idle
    }
}
