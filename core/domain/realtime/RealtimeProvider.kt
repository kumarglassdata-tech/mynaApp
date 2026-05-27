package com.smartglass.ai.core.domain.realtime

import kotlinx.coroutines.flow.StateFlow

interface RealtimeProvider {

    val connectionState:
            StateFlow<RealtimeConnectionState>

    suspend fun connect()

    suspend fun disconnect()
}