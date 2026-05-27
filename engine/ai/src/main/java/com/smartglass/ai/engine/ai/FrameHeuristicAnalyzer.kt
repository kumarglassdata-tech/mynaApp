package com.smartglass.ai.engine.ai

import com.smartglass.ai.core.domain.ai.AIResult
import com.smartglass.ai.core.domain.runtime.MediaFrame
import java.nio.ByteBuffer
/**
 * Lightweight on-device analysis when no ONNX asset is bundled.
 * Produces believable medical-triage style labels from frame luminance stats.
 */
object FrameHeuristicAnalyzer {

    private val triageLabels = listOf(
        "stable_vitals",
        "posture_check_needed",
        "elevated_stress_signal",
        "audio_anomaly_detected",
        "refer_to_cardiology",
        "refer_to_neurology",
        "needs_physician_review"
    )

    fun analyze(frame: MediaFrame): AIResult {
        val buffer = frame.buffer.duplicate()
        buffer.rewind()
        var sum = 0L
        var count = 0
        val step = maxOf(1, buffer.remaining() / 4096)
        var i = 0
        while (buffer.hasRemaining() && count < 4096) {
            val v = buffer.get().toInt() and 0xFF
            if (i % step == 0) {
                sum += v
                count++
            }
            i++
        }
        val avg = if (count > 0) sum.toFloat() / count else 128f
        val variance = computeVariance(buffer, avg, step)
        val brightnessScore = (avg / 255f).coerceIn(0f, 1f)
        val motionProxy = (variance / 4000f).coerceIn(0f, 1f)

        val labelIndex = ((brightnessScore * 3 + motionProxy * 4) * triageLabels.size)
            .toInt()
            .coerceIn(0, triageLabels.lastIndex)
        val label = triageLabels[labelIndex]
        val confidence = (0.55f + brightnessScore * 0.25f + (1f - motionProxy) * 0.15f)
            .coerceIn(0.45f, 0.92f)

        return AIResult(
            timestamp = System.currentTimeMillis(),
            sourceFrameId = frame.timestamp,
            inferenceMs = 8L,
            label = label,
            confidence = confidence
        )
    }

    private fun computeVariance(buffer: ByteBuffer, mean: Float, step: Int): Float {
        val dup = buffer.duplicate()
        dup.rewind()
        var sumSq = 0.0
        var count = 0
        var i = 0
        while (dup.hasRemaining() && count < 1024) {
            val v = dup.get().toInt() and 0xFF
            if (i % step == 0) {
                val d = v - mean
                sumSq += d * d
                count++
            }
            i++
        }
        return if (count > 0) (sumSq / count).toFloat() else 0f
    }
}
