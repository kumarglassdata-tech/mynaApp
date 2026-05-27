package com.smartglass.ai.core.domain.ai

import com.smartglass.ai.core.domain.runtime.MediaFrame

/**
 * Interface for components that convert raw media frames into model-ready tensors.
 */
interface FramePreprocessor {
    /**
     * Processes a single [MediaFrame] into a [ModelInput].
     */
    suspend fun preprocess(frame: MediaFrame): ModelInput
}
