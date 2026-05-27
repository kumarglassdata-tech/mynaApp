package com.smartglass.ai.engine.realtime

import com.smartglass.ai.core.domain.logging.RuntimeLogger
import com.smartglass.ai.core.domain.runtime.EngineState
import com.smartglass.ai.core.domain.runtime.RuntimeEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

class EngineCoordinator @Inject constructor(
    private val logger: RuntimeLogger
) {

    companion object {
        private const val TAG = "EngineCoordinator"
    }

    suspend fun waitUntilRunning(
        engine: RuntimeEngine
    ): Boolean {
        logger.d(TAG, "Waiting for engine readiness...")
        val result =
            withTimeoutOrNull(5000) {
                engine.state.first {
                    it is EngineState.Running ||
                    it is EngineState.Failed
                }
            }

        val success = result is EngineState.Running
        if (!success) {
            logger.w(TAG, "Engine failed to reach Running state: $result")
        }
        return success
    }

    suspend fun stopWithTimeout(
        engine: RuntimeEngine
    ): Boolean {
        logger.d(TAG, "Stopping engine with timeout...")
        val completed =
            withTimeoutOrNull(5000) {

                engine.stop()

                engine.state.first {
                    it is EngineState.Idle ||
                    it is EngineState.Failed
                }
            }

        if (completed == null) {
            logger.w(TAG, "Engine stop timed out")
        }
        return completed != null
    }
}