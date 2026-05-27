package com.smartglass.ai.engine.glasses

import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.smartglass.ai.core.domain.glasses.DeviceLinkType
import com.smartglass.ai.core.domain.glasses.GlassesConnectionState
import com.smartglass.ai.core.domain.glasses.GlassesDevice
import com.smartglass.ai.core.domain.logging.LogCategory
import com.smartglass.ai.core.domain.logging.RuntimeLogger
import com.smartglass.ai.core.domain.runtime.EngineState
import com.smartglass.ai.core.domain.runtime.GlassesProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BleGlassesEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val wifiScanner: WifiNearbyScanner,
    private val logger: RuntimeLogger
) : GlassesProvider {

    private val _state = MutableStateFlow<EngineState>(EngineState.Idle)
    override val state: StateFlow<EngineState> = _state.asStateFlow()

    private val _rssi = MutableStateFlow(0)
    override val rssi: StateFlow<Int> = _rssi.asStateFlow()

    private val _deviceName = MutableStateFlow<String?>(null)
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

    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter? = bluetoothManager?.adapter
    private val scanner = adapter?.bluetoothLeScanner
    private val mainHandler = Handler(Looper.getMainLooper())

    private var scanCallback: ScanCallback? = null
    private var classicDiscoveryReceiver: BroadcastReceiver? = null
    private var linkStateReceiver: BroadcastReceiver? = null
    private var bluetoothGatt: BluetoothGatt? = null
    private var gattTransportAttempt = 0
    private var connectedAddress: String? = null
    private var scanPhaseJob: Job? = null

    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var reconnectJob: Job? = null
    private val bleDevices = linkedMapOf<String, GlassesDevice>()
    private val wifiDevices = linkedMapOf<String, GlassesDevice>()

    companion object {
        private const val TAG = "BleGlassesEngine"
        private const val MAX_RETRIES = 3
        private const val RECONNECT_DELAY_MS = 2000L
        private const val BLE_SCAN_MS = 15_000L
        private const val CLASSIC_SCAN_MS = 12_000L
    }

    @SuppressLint("MissingPermission")
    override suspend fun start() {
        if (!prepareAdapter()) return
        if (_state.value is EngineState.Running || _state.value is EngineState.Starting) return
        logger.i(LogCategory.Runtime, TAG, "Starting BleGlassesEngine...")
        _state.value = EngineState.Starting
        _retryCount.value = 0
        startDiscovery()
    }

    @SuppressLint("MissingPermission")
    override fun startDiscovery() {
        stopDiscovery()

        if (!BluetoothPermissionHelper.hasScanPermissions(context)) {
            val missing = BluetoothPermissionHelper.missingPermissionLabels(context).joinToString(", ")
            val msg = "Missing permissions: $missing"
            logger.e(LogCategory.Runtime, TAG, msg)
            _scanDiagnostic.value = msg
            _connectionState.value = GlassesConnectionState.Failed
            return
        }

        if (!prepareAdapter()) return

        _connectionState.value = GlassesConnectionState.Scanning
        _scanDiagnostic.value = "Scanning Bluetooth (paired + nearby)…"
        bleDevices.clear()
        wifiDevices.clear()

        loadBondedDevices()
        publishMergedDevices()

        // BLE and classic discovery CANNOT run together on most Android phones.
        startBleScan()

        scanPhaseJob = engineScope.launch {
            delay(BLE_SCAN_MS)
            stopBleScanOnly()
            _scanDiagnostic.value = "Scanning classic Bluetooth…"
            startClassicDiscovery()
            delay(CLASSIC_SCAN_MS)
            stopClassicDiscoveryOnly()
            publishMergedDevices()
            val count = _discoveredDevices.value.count { it.linkType != DeviceLinkType.WIFI }
            _scanDiagnostic.value = if (count == 0) {
                "No Bluetooth devices found. Pair glasses in system Settings, enable Location, and scan again."
            } else {
                "Found $count Bluetooth device(s). Tap one to connect."
            }
            if (_connectionState.value == GlassesConnectionState.Scanning) {
                _connectionState.value = GlassesConnectionState.Disconnected
            }
        }

        startWifiDiscovery()
    }

    private fun prepareAdapter(): Boolean {
        if (adapter == null) {
            _scanDiagnostic.value = "This device has no Bluetooth adapter."
            _connectionState.value = GlassesConnectionState.Failed
            return false
        }
        if (!adapter.isEnabled) {
            _scanDiagnostic.value = "Bluetooth is off — turn it on in Settings."
            _connectionState.value = GlassesConnectionState.Failed
            return false
        }
        if (scanner == null) {
            _scanDiagnostic.value = "BLE scanner unavailable — try toggling Bluetooth."
            _connectionState.value = GlassesConnectionState.Failed
            return false
        }
        return true
    }

    @SuppressLint("MissingPermission")
    private fun loadBondedDevices() {
        adapter?.bondedDevices.orEmpty().forEach { device ->
            @Suppress("DEPRECATION")
            val alias = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                device.alias
            } else null
            val name = resolveDeviceName(alias, device.name, device.address)
            bleDevices[device.address] = GlassesDevice(
                name = name,
                address = device.address,
                rssi = -40,
                isBonded = true,
                linkType = DeviceLinkType.CLASSIC_BT
            )
        }
        logger.i(LogCategory.Runtime, TAG, "Paired devices loaded: ${bleDevices.size}")
    }

    @SuppressLint("MissingPermission")
    private fun startBleScan() {
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .setCallbackType(ScanSettings.CALLBACK_TYPE_ALL_MATCHES)
            .setMatchMode(ScanSettings.MATCH_MODE_AGGRESSIVE)
            .setReportDelay(0L)
            .build()

        scanCallback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                mainHandler.post { addBleScanResult(result) }
            }

            override fun onBatchScanResults(results: MutableList<ScanResult>) {
                mainHandler.post { results.forEach { addBleScanResult(it) } }
            }

            override fun onScanFailed(errorCode: Int) {
                mainHandler.post {
                    val msg = "BLE scan failed (code $errorCode). Check Location permission."
                    logger.e(LogCategory.Runtime, TAG, msg)
                    _scanDiagnostic.value = msg
                }
            }
        }

        try {
            if (adapter?.isDiscovering == true) adapter?.cancelDiscovery()
            logger.d(LogCategory.Runtime, TAG, "BLE scan started")
            scanner?.startScan(null, settings, scanCallback)
        } catch (e: SecurityException) {
            val msg = "BLE scan blocked: ${e.message}"
            logger.e(LogCategory.Runtime, TAG, msg, e)
            _scanDiagnostic.value = msg
            _connectionState.value = GlassesConnectionState.Failed
        }
    }

    @SuppressLint("MissingPermission")
    private fun stopBleScanOnly() {
        scanCallback?.let {
            try {
                scanner?.stopScan(it)
            } catch (e: SecurityException) {
                logger.e(LogCategory.Runtime, TAG, "stopScan failed", e)
            }
        }
        scanCallback = null
    }

    @SuppressLint("MissingPermission")
    private fun startClassicDiscovery() {
        if (adapter?.isDiscovering == true) return

        classicDiscoveryReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                when (intent?.action) {
                    BluetoothDevice.ACTION_FOUND -> {
                        val device = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                        } else {
                            @Suppress("DEPRECATION")
                            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                        } ?: return
                        val rssi = intent.getShortExtra(BluetoothDevice.EXTRA_RSSI, Short.MIN_VALUE).toInt()
                        mainHandler.post { addClassicDevice(device, rssi) }
                    }
                }
            }
        }

        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
        }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(classicDiscoveryReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(classicDiscoveryReceiver, filter)
        }

        try {
            adapter?.startDiscovery()
            logger.d(LogCategory.Runtime, TAG, "Classic discovery started")
        } catch (e: SecurityException) {
            logger.e(LogCategory.Runtime, TAG, "Classic discovery blocked", e)
        }
    }

    @SuppressLint("MissingPermission")
    private fun stopClassicDiscoveryOnly() {
        classicDiscoveryReceiver?.let {
            try {
                context.unregisterReceiver(it)
            } catch (_: IllegalArgumentException) {
            }
        }
        classicDiscoveryReceiver = null
        if (adapter?.isDiscovering == true) adapter?.cancelDiscovery()
    }

    @SuppressLint("MissingPermission")
    private fun startWifiDiscovery() {
        wifiScanner.startScan { networks ->
            mainHandler.post {
                networks.forEach { wifiDevices[it.address] = it }
                publishMergedDevices()
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun addBleScanResult(result: ScanResult) {
        val device = result.device
        val name = resolveDeviceName(
            result.scanRecord?.deviceName,
            device.name,
            device.address
        )
        bleDevices[device.address] = GlassesDevice(
            name = name,
            address = device.address,
            rssi = result.rssi,
            isBonded = device.bondState == BluetoothDevice.BOND_BONDED,
            linkType = DeviceLinkType.BLE
        )
        if (device.address == connectedAddress) _rssi.value = result.rssi
        publishMergedDevices()
    }

    @SuppressLint("MissingPermission")
    private fun addClassicDevice(device: BluetoothDevice, rssi: Int) {
        val name = resolveDeviceName(device.name, device.address)
        bleDevices[device.address] = GlassesDevice(
            name = name,
            address = device.address,
            rssi = rssi,
            isBonded = device.bondState == BluetoothDevice.BOND_BONDED,
            linkType = DeviceLinkType.CLASSIC_BT
        )
        publishMergedDevices()
    }

    private fun publishMergedDevices() {
        val merged = (bleDevices.values + wifiDevices.values).sortedWith(
            compareByDescending<GlassesDevice> { MetaGlassesMatcher.isMetaDevice(it.name) }
                .thenByDescending { it.isBonded }
                .thenByDescending { it.rssi }
        )
        _discoveredDevices.value = merged
        val meta = MetaGlassesMatcher.findPreferred(merged)
        if (meta != null) {
            logger.i(LogCategory.Runtime, TAG, "Meta glasses visible: ${meta.name} (${meta.address}) bonded=${meta.isBonded}")
        }
    }

    @SuppressLint("MissingPermission")
    override fun connectToMetaGlasses(preferredName: String): Boolean {
        val target = MetaGlassesMatcher.findPreferred(_discoveredDevices.value, preferredName)
            ?: MetaGlassesMatcher.findPreferred(bleDevices.values.toList(), preferredName)

        if (target == null) {
            _scanDiagnostic.value =
                "RB Meta glasses not found. Pair \"$preferredName\" in Settings → Bluetooth, then scan again."
            logger.w(LogCategory.Runtime, TAG, "Meta glasses not found for: $preferredName")
            return false
        }

        logger.i(LogCategory.Runtime, TAG, "Connecting to Meta glasses: ${target.name}")
        connectToDevice(target.address)
        return true
    }

    @SuppressLint("MissingPermission")
    private fun registerLinkStateReceiver(targetAddress: String) {
        unregisterLinkStateReceiver()
        linkStateReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val device = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent?.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent?.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                } ?: return
                if (device.address != targetAddress) return
                when (intent?.action) {
                    BluetoothDevice.ACTION_ACL_CONNECTED -> {
                        if (MetaGlassesMatcher.isMetaDevice(device.name ?: _deviceName.value)) {
                            logger.i(LogCategory.Runtime, TAG, "ACL connected (Meta): ${device.name}")
                            markMetaLinked(device.name ?: "RB Meta")
                        }
                    }
                    BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                        if (device.bondState == BluetoothDevice.BOND_BONDED) {
                            logger.i(LogCategory.Runtime, TAG, "Bonded with ${device.name}, opening GATT…")
                            engineScope.launch {
                                delay(500)
                                openGatt(device, autoConnect = true)
                            }
                        }
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(linkStateReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(linkStateReceiver, filter)
        }
    }

    private fun unregisterLinkStateReceiver() {
        linkStateReceiver?.let {
            try {
                context.unregisterReceiver(it)
            } catch (_: IllegalArgumentException) {
            }
        }
        linkStateReceiver = null
    }

    @SuppressLint("MissingPermission")
    private fun markMetaLinked(name: String) {
        _deviceName.value = name
        _connectionState.value = GlassesConnectionState.Connected
        _state.value = EngineState.Running
        _scanDiagnostic.value = "Linked to $name via Bluetooth. Camera/audio uses Meta AI when fully integrated."
    }

    @SuppressLint("MissingPermission")
    private fun isClassicProfileConnected(device: BluetoothDevice): Boolean {
        val manager = bluetoothManager ?: return false
        return try {
            // Check A2DP (Profile 2)
            val a2dp = manager.getConnectionState(device, BluetoothProfile.A2DP)
            
            // Check HEADSET (Profile 1) - some devices might throw if not supported
            val headset = try {
                manager.getConnectionState(device, BluetoothProfile.HEADSET)
            } catch (e: Exception) {
                BluetoothProfile.STATE_DISCONNECTED
            }

            headset == BluetoothProfile.STATE_CONNECTED || a2dp == BluetoothProfile.STATE_CONNECTED
        } catch (e: Exception) {
            logger.e(LogCategory.Runtime, TAG, "Failed to check classic profile state", e)
            false
        }
    }

    private fun resolveDeviceName(vararg candidates: String?): String {
        candidates.forEach { candidate ->
            val trimmed = candidate?.trim()
            if (!trimmed.isNullOrBlank() && trimmed != "null") return trimmed
        }
        return candidates.lastOrNull()?.takeIf { !it.isNullOrBlank() } ?: "Bluetooth device"
    }

    @SuppressLint("MissingPermission")
    override fun stopDiscovery() {
        scanPhaseJob?.cancel()
        scanPhaseJob = null
        stopBleScanOnly()
        stopClassicDiscoveryOnly()
        wifiScanner.stopScan()
        if (_connectionState.value == GlassesConnectionState.Scanning) {
            _connectionState.value = GlassesConnectionState.Disconnected
        }
    }

    @SuppressLint("MissingPermission")
    override fun connectToDevice(address: String) {
        val wifiOnly = wifiDevices.containsKey(address) && !bleDevices.containsKey(address)
        if (wifiOnly) {
            _deviceName.value = wifiDevices[address]?.name
            _connectionState.value = GlassesConnectionState.Connected
            _state.value = EngineState.Running
            _scanDiagnostic.value = "Wi‑Fi selected (use Bluetooth tab for glasses)."
            return
        }

        if (!BluetoothPermissionHelper.hasScanPermissions(context)) {
            _scanDiagnostic.value = "Cannot connect — grant Bluetooth permissions."
            return
        }

        val device = adapter?.getRemoteDevice(address) ?: return
        scanPhaseJob?.cancel()
        stopDiscovery()

        val displayName = bleDevices[address]?.name ?: device.name ?: address
        val isMeta = MetaGlassesMatcher.isMetaDevice(displayName)
        logger.i(LogCategory.Runtime, TAG, "Connecting to $displayName ($address) meta=$isMeta")
        _deviceName.value = displayName
        _connectionState.value = GlassesConnectionState.Connecting
        _scanDiagnostic.value = "Connecting to $displayName…"
        connectedAddress = address
        gattTransportAttempt = 0
        registerLinkStateReceiver(address)

        if (isMeta && device.bondState == BluetoothDevice.BOND_BONDED && isClassicProfileConnected(device)) {
            markMetaLinked(displayName)
            engineScope.launch {
                delay(800)
                openGatt(device, autoConnect = true)
            }
            return
        }

        if (device.bondState == BluetoothDevice.BOND_NONE) {
            _scanDiagnostic.value = "Pairing with $displayName in system Bluetooth…"
            device.createBond()
            return
        }

        openGatt(device, autoConnect = true)
    }

    @SuppressLint("MissingPermission")
    private fun openGatt(device: BluetoothDevice, autoConnect: Boolean) {
        bluetoothGatt?.close()
        val transport = when (gattTransportAttempt) {
            0 -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                BluetoothDevice.TRANSPORT_LE
            } else {
                BluetoothDevice.TRANSPORT_AUTO
            }
            1 -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                BluetoothDevice.TRANSPORT_AUTO
            } else {
                BluetoothDevice.TRANSPORT_AUTO
            }
            else -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                BluetoothDevice.TRANSPORT_BREDR
            } else {
                BluetoothDevice.TRANSPORT_AUTO
            }
        }
        gattTransportAttempt++
        try {
            bluetoothGatt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                device.connectGatt(context, autoConnect, gattCallback, transport)
            } else {
                device.connectGatt(context, autoConnect, gattCallback)
            }
            logger.d(LogCategory.Runtime, TAG, "GATT connect attempt $gattTransportAttempt transport=$transport")
        } catch (e: SecurityException) {
            _scanDiagnostic.value = "Connect failed: ${e.message}"
            _connectionState.value = GlassesConnectionState.Failed
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            mainHandler.post {
                val deviceAddress = gatt.device.address
                when {
                    status == BluetoothGatt.GATT_SUCCESS && newState == BluetoothProfile.STATE_CONNECTED -> {
                        logger.i(LogCategory.Runtime, TAG, "GATT connected: $deviceAddress")
                        _connectionState.value = GlassesConnectionState.Connected
                        _state.value = EngineState.Running
                        _retryCount.value = 0
                        _scanDiagnostic.value = "Connected to ${_deviceName.value}"
                        gatt.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH)
                        engineScope.launch {
                            delay(400)
                            gatt.discoverServices()
                        }
                    }
                    newState == BluetoothProfile.STATE_DISCONNECTED -> {
                        val device = gatt.device
                        if (MetaGlassesMatcher.isMetaDevice(device.name ?: _deviceName.value) &&
                            isClassicProfileConnected(device)
                        ) {
                            markMetaLinked(device.name ?: _deviceName.value ?: "RB Meta")
                        } else if (status != BluetoothGatt.GATT_SUCCESS) {
                            gatt.close()
                            tryNextTransportOrFail(gatt.device, status)
                        } else {
                            handleDisconnect()
                        }
                    }
                    status != BluetoothGatt.GATT_SUCCESS -> {
                        gatt.close()
                        tryNextTransportOrFail(gatt.device, status)
                    }
                }
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                _discoveredServices.value = gatt.services.map { it.uuid.toString() }
            }
        }
    }

    private fun handleDisconnect() {
        _connectionState.value = GlassesConnectionState.Disconnected
        _scanDiagnostic.value = "Disconnected"
        if (_state.value is EngineState.Running) scheduleReconnect()
    }

    @SuppressLint("MissingPermission")
    private fun tryNextTransportOrFail(device: BluetoothDevice, status: Int) {
        if (gattTransportAttempt < 3) {
            _scanDiagnostic.value = "Retrying connection (attempt ${gattTransportAttempt + 1}/3)…"
            engineScope.launch {
                delay(600)
                openGatt(device, autoConnect = device.bondState == BluetoothDevice.BOND_BONDED)
            }
        } else if (MetaGlassesMatcher.isMetaDevice(device.name ?: _deviceName.value) &&
            isClassicProfileConnected(device)
        ) {
            markMetaLinked(device.name ?: _deviceName.value ?: "RB Meta")
        } else {
            handleConnectionFailure("GATT status $status")
        }
    }

    private fun handleConnectionFailure(reason: String) {
        _scanDiagnostic.value = "Connection failed: $reason"
        if (_retryCount.value < MAX_RETRIES) {
            scheduleReconnect()
        } else {
            _state.value = EngineState.Failed(reason)
            _connectionState.value = GlassesConnectionState.Failed
        }
    }

    @SuppressLint("MissingPermission")
    private fun scheduleReconnect() {
        if (reconnectJob?.isActive == true) return
        _connectionState.value = GlassesConnectionState.RetryPending
        _retryCount.update { it + 1 }
        reconnectJob = engineScope.launch {
            delay(RECONNECT_DELAY_MS)
            connectedAddress?.let { connectToDevice(it) } ?: startDiscovery()
        }
    }

    @SuppressLint("MissingPermission")
    override suspend fun stop() {
        stopDiscovery()
        unregisterLinkStateReceiver()
        bluetoothGatt?.disconnect()
        bluetoothGatt?.close()
        bluetoothGatt = null
        connectedAddress = null
        _deviceName.value = null
        _discoveredServices.value = emptyList()
        bleDevices.clear()
        wifiDevices.clear()
        _discoveredDevices.value = emptyList()
        _connectionState.value = GlassesConnectionState.Disconnected
        _state.value = EngineState.Idle
        _scanDiagnostic.value = ""
    }
}
