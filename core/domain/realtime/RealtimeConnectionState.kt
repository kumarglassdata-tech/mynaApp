package com.smartglass.ai.core.domain.realtime

sealed class RealtimeConnectionState {

    data object Disconnected
        : RealtimeConnectionState()

    data object Connecting
        : RealtimeConnectionState()

    data object Connected
        : RealtimeConnectionState()

    data class Failed(
        val reason: String
    ) : RealtimeConnectionState()
}