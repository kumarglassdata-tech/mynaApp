package com.smartglass.ai.core.domain.ai

/**
 * Interface representing a generic AI model.
 */
interface AIModel {
    /**
     * Loads the model into memory.
     */
    suspend fun load()

    /**
     * Closes and releases model resources.
     */
    fun close()
}
