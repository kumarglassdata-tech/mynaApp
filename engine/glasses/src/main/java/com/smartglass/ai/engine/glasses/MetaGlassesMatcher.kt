package com.smartglass.ai.engine.glasses

import com.smartglass.ai.core.domain.glasses.GlassesDevice

/**
 * Identifies Ray-Ban Meta / Meta AI glasses by advertised or paired names (e.g. "RB Meta019G").
 */
object MetaGlassesMatcher {

    private val NAME_PATTERNS = listOf(
        "RB META",
        "RAY-BAN",
        "RAYBAN",
        "META GLASS",
        "META RAY",
        "META019",
        "META 019"
    )

    fun isMetaDevice(name: String?): Boolean {
        if (name.isNullOrBlank()) return false
        val upper = name.uppercase()
        return NAME_PATTERNS.any { upper.contains(it) } ||
            (upper.startsWith("RB ") && upper.contains("META"))
    }

    fun findPreferred(
        devices: List<GlassesDevice>,
        preferredSubstring: String = "RB Meta019G"
    ): GlassesDevice? {
        val exact = devices.filter { device ->
            device.name?.contains(preferredSubstring, ignoreCase = true) == true
        }
        if (exact.isNotEmpty()) {
            return exact.maxByOrNull { score(it) }
        }
        return devices.filter { isMetaDevice(it.name) }
            .maxByOrNull { score(it) }
    }

    private fun score(device: GlassesDevice): Int {
        var s = device.rssi
        if (device.isBonded) s += 200
        if (device.name?.contains("019", ignoreCase = true) == true) s += 50
        return s
    }
}
