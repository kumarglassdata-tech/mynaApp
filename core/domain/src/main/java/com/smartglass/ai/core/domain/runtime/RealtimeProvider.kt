package com.smartglass.ai.core.domain.runtime

import com.smartglass.ai.core.domain.realtime.RealtimeConnectionState
import kotlinx.coroutines.flow.StateFlow

interface RealtimeProvider : RuntimeEngine {
    val connectionState: StateFlow<RealtimeConnectionState>
    val roomName: StateFlow<String?>
    val rttMs: StateFlow<Long>

    suspend fun publishData(data: String)
}
