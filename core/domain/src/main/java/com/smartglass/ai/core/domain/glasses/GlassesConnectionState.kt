package com.smartglass.ai.core.domain.glasses

/**
 * Represents the connection lifecycle of smart glasses.
 */
enum class GlassesConnectionState {
    Disconnected,
    Scanning,
    Connecting,
    Connected,
    RetryPending,
    Reconnecting,
    Failed
}
