package com.smartglass.ai.engine.glasses

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.wifi.WifiManager
import android.os.Build
import com.smartglass.ai.core.domain.glasses.DeviceLinkType
import com.smartglass.ai.core.domain.glasses.GlassesDevice
import com.smartglass.ai.core.domain.logging.LogCategory
import com.smartglass.ai.core.domain.logging.RuntimeLogger
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WifiNearbyScanner @Inject constructor(
    @ApplicationContext private val context: Context,
    private val logger: RuntimeLogger
) {
    private val wifiManager =
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager

    private var receiver: BroadcastReceiver? = null
    private var onResults: ((List<GlassesDevice>) -> Unit)? = null

    @SuppressLint("MissingPermission")
    fun startScan(onResults: (List<GlassesDevice>) -> Unit) {
        stopScan()
        this.onResults = onResults

        receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action != WifiManager.SCAN_RESULTS_AVAILABLE_ACTION) return
                val results = wifiManager.scanResults.orEmpty()
                val devices = results.map { ap ->
                    GlassesDevice(
                        name = ap.SSID?.trim('"')?.takeIf { it.isNotBlank() && it != "<unknown ssid>" }
                            ?: "Wi‑Fi ${ap.BSSID}",
                        address = ap.BSSID,
                        rssi = ap.level,
                        isBonded = false,
                        linkType = DeviceLinkType.WIFI
                    )
                }.distinctBy { it.address }
                logger.d(LogCategory.Runtime, "WifiNearbyScanner", "Wi‑Fi scan: ${devices.size} networks")
                onResults(devices)
            }
        }

        val filter = IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(receiver, filter)
        }

        @Suppress("DEPRECATION")
        val started = wifiManager.startScan()
        if (!started) {
            logger.w(LogCategory.Runtime, "WifiNearbyScanner", "Wi‑Fi scan request failed — enable Wi‑Fi")
        }
    }

    fun stopScan() {
        receiver?.let {
            try {
                context.unregisterReceiver(it)
            } catch (_: IllegalArgumentException) {
            }
        }
        receiver = null
        onResults = null
    }
}
