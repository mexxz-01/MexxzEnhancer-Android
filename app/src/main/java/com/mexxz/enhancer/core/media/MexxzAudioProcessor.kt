package com.mexxz.enhancer.core.media

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.mexxz.enhancer.core.model.AudioParams
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.tanh

/**
 * Real-time & Transformer-compatible Media3 AudioProcessor providing
 * volume gain, fade-in/out envelopes, voice-clarity EQ/soft-limiter, and mute toggle.
 */
@UnstableApi
class MexxzAudioProcessor : BaseAudioProcessor() {

    @Volatile var params: AudioParams = AudioParams()
    @Volatile var totalDurationSec: Float = 0f

    private var samplesProcessedPerChannel: Long = 0L
    private var prevLowPassSample: Float = 0f

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        return inputAudioFormat
    }

    override fun isActive(): Boolean {
        val p = params
        return inputAudioFormat != AudioProcessor.AudioFormat.NOT_SET &&
            (p.muted || abs(p.volumeGain - 1f) > 0.01f || p.fadeInSec > 0.01f || p.fadeOutSec > 0.01f || p.voiceClarity > 0.01f)
    }

    override fun onFlush() {
        samplesProcessedPerChannel = 0L
        prevLowPassSample = 0f
    }

    override fun onReset() {
        samplesProcessedPerChannel = 0L
        prevLowPassSample = 0f
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val p = params
        val outBuf = replaceOutputBuffer(remaining)
        val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        val sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8000)

        if (p.muted) {
            inputBuffer.position(inputBuffer.limit())
            val frameCount = remaining / (channels * 2)
            samplesProcessedPerChannel += frameCount
            repeat(remaining) { outBuf.put(0) }
            outBuf.flip()
            return
        }

        val totalSec = totalDurationSec
        val clarity = p.voiceClarity.coerceIn(0f, 1f)
        val baseGain = p.volumeGain.coerceIn(0f, 2.5f)
        val hpAlpha = 0.85f

        while (inputBuffer.hasRemaining()) {
            val tSec = samplesProcessedPerChannel.toFloat() / sampleRate.toFloat()
            var fade = 1f
            if (p.fadeInSec > 0.01f && tSec < p.fadeInSec) {
                fade *= (tSec / p.fadeInSec).coerceIn(0f, 1f)
            }
            if (p.fadeOutSec > 0.01f && totalSec > 0.1f) {
                val distFromEnd = (totalSec - tSec).coerceAtLeast(0f)
                if (distFromEnd < p.fadeOutSec) {
                    fade *= (distFromEnd / p.fadeOutSec).coerceIn(0f, 1f)
                }
            }
            val effectiveGain = baseGain * fade

            for (ch in 0 until channels) {
                if (inputBuffer.remaining() < 2) break
                val rawSample = inputBuffer.short.toFloat() / 32768f
                var processed = rawSample * effectiveGain

                if (clarity > 0.01f) {
                    // Subtle low-cut / vocal presence lift + soft-knee tanh compressor
                    prevLowPassSample = prevLowPassSample * hpAlpha + processed * (1f - hpAlpha)
                    val highPass = processed - prevLowPassSample * 0.6f
                    val boosted = processed * (1f - clarity * 0.25f) + highPass * (clarity * 0.85f)
                    processed = tanh(boosted * (1f + clarity * 0.45f))
                }

                val clamped = max(-1f, min(1f, processed))
                val outShort = (clamped * 32767f).roundToInt().coerceIn(-32768, 32767).toShort()
                outBuf.putShort(outShort)
            }
            samplesProcessedPerChannel++
        }
        outBuf.flip()
    }
}
