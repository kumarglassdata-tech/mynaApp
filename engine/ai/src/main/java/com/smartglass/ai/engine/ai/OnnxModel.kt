package com.smartglass.ai.engine.ai

import android.content.Context
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import com.smartglass.ai.core.domain.ai.AIModel
import com.smartglass.ai.core.domain.ai.ModelInput
import com.smartglass.ai.core.domain.logging.LogCategory
import com.smartglass.ai.core.domain.logging.RuntimeLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.FloatBuffer

/**
 * Wrapper for an ONNX model.
 */
class OnnxModel(
    private val context: Context,
    private val modelAssetPath: String,
    private val logger: RuntimeLogger
) : AIModel {

    private var ortEnv: OrtEnvironment? = null
    private var ortSession: OrtSession? = null

    companion object {
        private const val TAG = "OnnxModel"
    }

    override suspend fun load() = withContext(Dispatchers.IO) {
        try {
            logger.d(LogCategory.AI, TAG, "Loading ONNX model from assets: $modelAssetPath")
            ortEnv = OrtEnvironment.getEnvironment()
            val modelBytes = context.assets.open(modelAssetPath).use { it.readBytes() }
            ortSession = ortEnv?.createSession(modelBytes)
            logger.i(LogCategory.AI, TAG, "ONNX session initialized successfully")
        } catch (e: Exception) {
            logger.e(LogCategory.AI, TAG, "Failed to load ONNX model", e)
            throw e
        }
    }

    /**
     * Executes inference on real input data.
     */
    fun runInference(input: ModelInput): Pair<String, Float> {
        val session = ortSession ?: throw IllegalStateException("Model not loaded")
        val env = ortEnv ?: throw IllegalStateException("Environment not initialized")

        val tensor = OnnxTensor.createTensor(env, input.buffer, input.shape)

        return try {
            val inputName = session.inputNames.iterator().next()
            val results = session.run(mapOf(inputName to tensor))
            results.use {
                // Phase 3: Real ONNX Output Parsing
                val outputValue = results.get(0)
                if (outputValue is OnnxTensor) {
                    val floatBuffer = outputValue.floatBuffer
                    val floatArray = FloatArray(floatBuffer.remaining())
                    floatBuffer.get(floatArray)
                    
                    // Argmax logic
                    var maxIdx = -1
                    var maxVal = Float.NEGATIVE_INFINITY
                    for (i in floatArray.indices) {
                        if (floatArray[i] > maxVal) {
                            maxVal = floatArray[i]
                            maxIdx = i
                        }
                    }
                    
                    "class_$maxIdx" to maxVal
                } else {
                    "unknown" to 0f
                }
            }
        } finally {
            tensor.close()
        }
    }

    /**
     * Executes a minimal inference proof with a dummy tensor.
     */
    fun runInferenceProof(): Pair<String, Float> {
        val session = ortSession ?: throw IllegalStateException("Model not loaded")
        val env = ortEnv ?: throw IllegalStateException("Environment not initialized")

        val shape = longArrayOf(1, 3, 224, 224)
        val floatBuffer = FloatBuffer.allocate(1 * 3 * 224 * 224)
        val tensor = OnnxTensor.createTensor(env, floatBuffer, shape)

        return try {
            val inputName = session.inputNames.iterator().next()
            val results = session.run(mapOf(inputName to tensor))
            results.use {
                "proof_success" to 1.0f
            }
        } finally {
            tensor.close()
        }
    }

    override fun close() {
        ortSession?.close()
        ortSession = null
        ortEnv?.close()
        ortEnv = null
        logger.d(LogCategory.AI, TAG, "ONNX resources released")
    }
}
