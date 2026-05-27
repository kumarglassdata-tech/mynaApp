package com.smartglass.ai.core.domain.runtime

import com.smartglass.ai.core.domain.glasses.GlassesConnectionState
import com.smartglass.ai.core.domain.glasses.GlassesDevice
import kotlinx.coroutines.flow.StateFlow

interface GlassesProvider : RuntimeEngine {
    val rssi: StateFlow<Int>
    val deviceName: StateFlow<String?>
    val connectionState: StateFlow<GlassesConnectionState>
    val retryCount: StateFlow<Int>
    val discoveredServices: StateFlow<List<String>>
    val discoveredDevices: StateFlow<List<GlassesDevice>>
    val scanDiagnostic: StateFlow<String>

    fun startDiscovery()
    fun stopDiscovery()
    fun connectToDevice(address: String)

    /** Connect to Ray-Ban Meta glasses (e.g. RB Meta019G) if present in scan or paired list. */
    fun connectToMetaGlasses(preferredName: String = "RB Meta019G"): Boolean
}
