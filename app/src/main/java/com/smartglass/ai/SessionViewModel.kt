package com.smartglass.ai

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartglass.ai.core.domain.runtime.SessionState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SessionViewModel @Inject constructor(
    private val connectionManager: RuntimeConnectionManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(SessionState())
    val uiState: StateFlow<SessionState> = _uiState.asStateFlow()

    private val _scanStatus = MutableStateFlow("Waiting for runtime…")
    val scanStatus: StateFlow<String> = _scanStatus.asStateFlow()

    init {
        observeServiceState()
    }

    private fun observeServiceState() {
        viewModelScope.launch {
            connectionManager.isBound.collectLatest { bound ->
                if (bound) {
                    _scanStatus.value = "Runtime connected"
                    connectionManager.getServiceSessionState()?.collect { state ->
                        _uiState.value = state
                        if (state.bleScanMessage.isNotBlank()) {
                            _scanStatus.value = state.bleScanMessage
                        }
                    }
                } else {
                    _scanStatus.value = "Connecting to runtime service…"
                }
            }
        }
    }

    fun startRuntime() {
        viewModelScope.launch {
            connectionManager.awaitBound()
            connectionManager.startRuntime()
        }
    }

    fun stopRuntime() {
        viewModelScope.launch {
            connectionManager.awaitBound()
            connectionManager.stopRuntime()
        }
    }

    fun startDiscovery() {
        viewModelScope.launch {
            _scanStatus.value = "Starting Bluetooth & Wi‑Fi scan…"
            connectionManager.awaitBound()
            connectionManager.startDiscovery()
            _scanStatus.value = "Scanning nearby devices…"
        }
    }

    fun stopDiscovery() {
        viewModelScope.launch {
            connectionManager.awaitBound()
            connectionManager.stopDiscovery()
        }
    }

    fun connectToDevice(address: String) {
        viewModelScope.launch {
            connectionManager.awaitBound()
            connectionManager.connectToDevice(address)
        }
    }

    /** Finds RB Meta019G (or similar) and starts connection. */
    fun connectToMetaGlasses(deviceName: String = "RB Meta019G") {
        viewModelScope.launch {
            connectionManager.awaitBound()
            _scanStatus.value = "Looking for $deviceName…"
            connectionManager.startDiscovery()
            delay(2000)
            val found = connectionManager.connectToMetaGlasses(deviceName)
            if (!found) {
                _scanStatus.value =
                    "Could not find $deviceName. Pair it in Settings → Bluetooth, keep glasses on, then tap Connect RB Meta."
            }
        }
    }
}
