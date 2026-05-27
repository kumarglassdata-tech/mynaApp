package com.smartglass.ai.engine.glasses

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

object BluetoothPermissionHelper {

    fun requiredScanPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.ACCESS_FINE_LOCATION
            )
        } else {
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.BLUETOOTH,
                Manifest.permission.BLUETOOTH_ADMIN
            )
        }
    }

    fun hasScanPermissions(context: Context): Boolean {
        return requiredScanPermissions().all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun missingPermissionLabels(context: Context): List<String> {
        return requiredScanPermissions()
            .filter {
                ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
            }
            .map { permission ->
                when (permission) {
                    Manifest.permission.BLUETOOTH_SCAN -> "Nearby devices (Bluetooth scan)"
                    Manifest.permission.BLUETOOTH_CONNECT -> "Bluetooth connect"
                    Manifest.permission.ACCESS_FINE_LOCATION -> "Location (required for BLE scan on this device)"
                    else -> permission
                }
            }
    }
}
