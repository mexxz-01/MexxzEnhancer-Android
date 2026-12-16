package com.mexxz.enhancer.app

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.mexxz.enhancer.engine.NativeBridge
import com.mexxz.enhancer.model.EnhancementSliders
import java.nio.ByteBuffer
import kotlin.math.roundToInt

object FrameAnalyzer {
    private val SAMPLE_FRACTIONS = floatArrayOf(0.10f, 0.25f, 0.50f, 0.70f, 0.88f)

    fun estimateForVideo(context: Context, uri: Uri, durationMs: Long): EnhancementSliders {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val sums = IntArray(7)
            var samples = 0
            val durUs = (durationMs.coerceAtLeast(1000L)) * 1000L

            for (frac in SAMPLE_FRACTIONS) {
                val timeUs = (durUs * frac).toLong()
                val bmp = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: continue
                val argb = if (bmp.config != Bitmap.Config.ARGB_8888) {
                    bmp.copy(Bitmap.Config.ARGB_8888, false).also { bmp.recycle() }
                } else {
                    bmp
                }
                val buf = ByteBuffer.allocateDirect(argb.byteCount)
                argb.copyPixelsToBuffer(buf)
                buf.rewind()
                val est = NativeBridge.analyzeFrameQuality(buf, argb.width, argb.height)
                argb.recycle()

                if (est.size == 7) {
                    for (i in 0 until 7) sums[i] += est[i]
                    samples++
                }
            }

            if (samples == 0) return EnhancementSliders.AUTO_PRESET
            EnhancementSliders(
                recoverDetails = (sums[0].toFloat() / samples).roundToInt(),
                revertCompression = (sums[1].toFloat() / samples).roundToInt(),
                sharpen = (sums[2].toFloat() / samples).roundToInt(),
                reduceNoise = (sums[3].toFloat() / samples).roundToInt(),
                deblur = (sums[4].toFloat() / samples).roundToInt(),
                dehalo = (sums[5].toFloat() / samples).roundToInt(),
                recoverOriginal = (sums[6].toFloat() / samples).roundToInt()
            )
        } catch (_: Throwable) {
            EnhancementSliders.AUTO_PRESET
        } finally {
            runCatching { retriever.release() }
        }
    }
}
