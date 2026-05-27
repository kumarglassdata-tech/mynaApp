package com.smartglass.ai.core.domain.glasses

/**
 * Represents a discovered or connected smart glass device.
 */
data class GlassesDevice(
    val name: String?,
    val address: String,
    val rssi: Int = 0,
    val isBonded: Boolean = false,
    val linkType: DeviceLinkType = DeviceLinkType.BLE
)
