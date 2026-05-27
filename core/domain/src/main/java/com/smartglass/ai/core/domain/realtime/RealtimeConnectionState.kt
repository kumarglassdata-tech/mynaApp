package com.smartglass.ai.core.domain.realtime

enum class RealtimeConnectionState {
    Disconnected,
    Connecting,
    Connected,
    Failed,
    Retrying
}
