package com.smartglass.ai.engine.glasses

import com.smartglass.ai.core.domain.glasses.GlassesConnectionState
import com.smartglass.ai.core.domain.glasses.GlassesDevice
import com.smartglass.ai.core.domain.runtime.EngineState
import com.smartglass.ai.core.domain.runtime.GlassesProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class FakeGlassesEngine : GlassesProvider {
    private val _state = MutableStateFlow<EngineState>(EngineState.Idle)
    override val state: StateFlow<EngineState> = _state

    private val _rssi = MutableStateFlow(-50)
    override val rssi: StateFlow<Int> = _rssi.asStateFlow()

    private val _deviceName = MutableStateFlow<String?>("Fake-Glasses")
    override val deviceName: StateFlow<String?> = _deviceName.asStateFlow()

    private val _connectionState = MutableStateFlow(GlassesConnectionState.Disconnected)
    override val connectionState: StateFlow<GlassesConnectionState> = _connectionState.asStateFlow()

    private val _retryCount = MutableStateFlow(0)
    override val retryCount: StateFlow<Int> = _retryCount.asStateFlow()

    private val _discoveredServices = MutableStateFlow<List<String>>(emptyList())
    override val discoveredServices: StateFlow<List<String>> = _discoveredServices.asStateFlow()

    private val _discoveredDevices = MutableStateFlow<List<GlassesDevice>>(emptyList())
    override val discoveredDevices: StateFlow<List<GlassesDevice>> = _discoveredDevices.asStateFlow()

    private val _scanDiagnostic = MutableStateFlow("")
    override val scanDiagnostic: StateFlow<String> = _scanDiagnostic.asStateFlow()

    override suspend fun start() {
        _state.value = EngineState.Starting
        _connectionState.value = GlassesConnectionState.Scanning
        delay(1000)
        _connectionState.value = GlassesConnectionState.Connecting
        delay(500)
        _connectionState.value = GlassesConnectionState.Connected
        _discoveredServices.value = listOf("0000180D-0000-1000-8000-00805F9B34FB", "0000180A-0000-1000-8000-00805F9B34FB")
        _state.value = EngineState.Running
    }

    override suspend fun stop() {
        _state.value = EngineState.Idle
        _connectionState.value = GlassesConnectionState.Disconnected
        _discoveredServices.value = emptyList()
    }

    override fun startDiscovery() {
        _discoveredDevices.value = listOf(
            GlassesDevice("SmartGlass-X1", "00:11:22:33:44:55", -65, true),
            GlassesDevice("Generic BLE", "AA:BB:CC:DD:EE:FF", -80, false)
        )
    }

    override fun stopDiscovery() {
        _discoveredDevices.value = emptyList()
    }

    override fun connectToDevice(address: String) {
        // Mock connection
    }

    override fun connectToMetaGlasses(preferredName: String): Boolean = false
}
