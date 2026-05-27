package com.smartglass.ai.engine.ai

import com.smartglass.ai.core.domain.ai.FramePreprocessor
import com.smartglass.ai.core.domain.ai.ModelInput
import com.smartglass.ai.core.domain.runtime.MediaFrame
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.FloatBuffer
import kotlin.system.measureTimeMillis

/**
 * Implementation of [FramePreprocessor] that converts YUV frames (Y-plane) to RGB tensors.
 * 
 * Note: For 4C Proof, we use the Y-plane to build a grayscale RGB tensor [1, 3, 224, 224].
 * This avoids full YUV->RGB complexity while proving real pixel flow.
 */
class YuvFramePreprocessor(
    private val targetWidth: Int = 224,
    private val targetHeight: Int = 224
) : FramePreprocessor {

    override suspend fun preprocess(frame: MediaFrame): ModelInput = withContext(Dispatchers.Default) {
        val floatBuffer = FloatBuffer.allocate(1 * 3 * targetWidth * targetHeight)
        
        val latency = measureTimeMillis {
            val yBuffer = frame.buffer
            yBuffer.rewind()
            
            // Map real pixels from Y-plane into NCHW tensor
            // We take the center crop or top-left depending on frame size
            val startX = (frame.width - targetWidth).coerceAtLeast(0) / 2
            val startY = (frame.height - targetHeight).coerceAtLeast(0) / 2
            
            for (y in 0 until targetHeight) {
                for (x in 0 until targetWidth) {
                    val srcX = startX + x
                    val srcY = startY + y
                    
                    val pixelVal = if (srcX < frame.width && srcY < frame.height) {
                        val index = srcY * frame.planeStride + srcX * frame.pixelStride
                        if (index < yBuffer.limit()) {
                            yBuffer.get(index).toInt() and 0xFF
                        } else 0
                    } else 0
                    
                    val normalized = pixelVal / 255f
                    
                    // NCHW format: [1, 3, 224, 224]
                    val planeSize = targetWidth * targetHeight
                    val pixelOffset = y * targetWidth + x
                    
                    // Duplicate Y into R, G, B channels
                    floatBuffer.put(0 * planeSize + pixelOffset, normalized)
                    floatBuffer.put(1 * planeSize + pixelOffset, normalized)
                    floatBuffer.put(2 * planeSize + pixelOffset, normalized)
                }
            }
            floatBuffer.rewind()
        }

        ModelInput(
            buffer = floatBuffer,
            shape = longArrayOf(1, 3, targetWidth.toLong(), targetHeight.toLong()),
            preprocessingLatencyMs = latency
        )
    }
}
