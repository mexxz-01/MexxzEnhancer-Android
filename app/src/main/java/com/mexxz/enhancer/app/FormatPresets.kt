package com.mexxz.enhancer.app

import android.media.MediaCodecInfo
import android.media.MediaFormat
import com.mexxz.enhancer.model.OutputFormatPreset
import com.mexxz.enhancer.model.ScaleAspectMode
import com.mexxz.enhancer.model.UpscaleTarget
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object FormatPresets {
    const val MIN_KBPS = 500
    const val MAX_KBPS = 200_000

    fun even(v: Int): Int = max(2, v and 1.inv())

    fun computeCropRect(
        srcW: Int,
        srcH: Int,
        aspectMode: ScaleAspectMode
    ): IntArray {
        if (srcW <= 0 || srcH <= 0) return intArrayOf(0, 0, srcW, srcH)
        val targetRatio = aspectMode.ratio ?: return intArrayOf(0, 0, even(srcW), even(srcH))
        val curRatio = srcW.toFloat() / srcH.toFloat()
        var cropW = srcW
        var cropH = srcH
        if (kotlin.math.abs(curRatio - targetRatio) > 0.01f) {
            if (curRatio > targetRatio) {
                cropW = even((srcH * targetRatio).roundToInt()).coerceIn(2, srcW)
            } else {
                cropH = even((srcW / targetRatio).roundToInt()).coerceIn(2, srcH)
            }
        }
        val cropX = ((srcW - cropW) / 2) and 1.inv()
        val cropY = ((srcH - cropH) / 2) and 1.inv()
        return intArrayOf(cropX.coerceAtLeast(0), cropY.coerceAtLeast(0), even(cropW), even(cropH))
    }

    fun computeTargetDimensions(
        srcW: Int,
        srcH: Int,
        target: UpscaleTarget,
        aspectMode: ScaleAspectMode = ScaleAspectMode.SOURCE,
        maxLongSide: Int = 4096
    ): Pair<Int, Int> {
        if (srcW <= 0 || srcH <= 0) return 1920 to 1080
        val crop = computeCropRect(srcW, srcH, aspectMode)
        val effW = crop[2]
        val effH = crop[3]
        val scale = if (target.shortSidePx != null) {
            val shortSide = min(effW, effH).toFloat()
            target.shortSidePx.toFloat() / shortSide
        } else {
            target.scale
        }
        val exactRatio = aspectMode.ratio
        var outW: Int
        var outH: Int
        if (exactRatio != null) {
            if (exactRatio >= 1f) {
                outH = (effH * scale).roundToInt()
                outW = (outH * exactRatio).roundToInt()
            } else {
                outW = (effW * scale).roundToInt()
                outH = (outW / exactRatio).roundToInt()
            }
        } else {
            outW = (effW * scale).roundToInt()
            outH = (effH * scale).roundToInt()
        }

        val longSide = max(outW, outH)
        if (longSide > maxLongSide) {
            val clampFactor = maxLongSide.toFloat() / longSide.toFloat()
            outW = (outW * clampFactor).roundToInt()
            outH = (outH * clampFactor).roundToInt()
        }
        return even(outW) to even(outH)
    }

    fun computeBitrateBps(
        width: Int,
        height: Int,
        fps: Float,
        userBitrateMbps: Float?,
        preset: OutputFormatPreset
    ): Int {
        if (userBitrateMbps != null && userBitrateMbps > 0f) {
            val kbps = (userBitrateMbps * 1000f).roundToInt().coerceIn(MIN_KBPS, MAX_KBPS)
            return kbps * 1000
        }
        val pixelsPerSec = width.toDouble() * height.toDouble() * fps.coerceAtLeast(15f)
        val bpp = when (preset) {
            OutputFormatPreset.H264_HIGH_HW -> 0.14
            OutputFormatPreset.H265_MAIN_HW -> 0.10
            OutputFormatPreset.H265_MAIN10_HW -> 0.115
            OutputFormatPreset.AV1_HW -> 0.085
        }
        return (pixelsPerSec * bpp).roundToInt().coerceIn(2_000_000, 120_000_000)
    }

    fun buildEncoderFormat(
        width: Int,
        height: Int,
        fps: Float,
        preset: OutputFormatPreset,
        hdr: Boolean,
        userBitrateMbps: Float?,
        colorFormat: Int = MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible
    ): MediaFormat {
        val format = MediaFormat.createVideoFormat(preset.mimeType, width, height)
        format.setInteger(MediaFormat.KEY_COLOR_FORMAT, colorFormat)
        format.setInteger(MediaFormat.KEY_BIT_RATE, computeBitrateBps(width, height, fps, userBitrateMbps, preset))
        format.setFloat(MediaFormat.KEY_FRAME_RATE, fps)
        format.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)

        if (preset == OutputFormatPreset.H264_HIGH_HW) {
            format.setInteger(MediaFormat.KEY_PROFILE, MediaCodecInfo.CodecProfileLevel.AVCProfileHigh)
            format.setInteger(MediaFormat.KEY_LEVEL, MediaCodecInfo.CodecProfileLevel.AVCLevel51)
        } else if (preset == OutputFormatPreset.H265_MAIN10_HW || (preset.mimeType == "video/hevc" && hdr)) {
            format.setInteger(MediaFormat.KEY_PROFILE, MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10)
        }

        if (hdr) {
            format.setInteger(MediaFormat.KEY_COLOR_STANDARD, MediaFormat.COLOR_STANDARD_BT2020)
            format.setInteger(MediaFormat.KEY_COLOR_TRANSFER, MediaFormat.COLOR_TRANSFER_ST2084)
            format.setInteger(MediaFormat.KEY_COLOR_RANGE, MediaFormat.COLOR_RANGE_LIMITED)
        } else {
            format.setInteger(MediaFormat.KEY_COLOR_STANDARD, MediaFormat.COLOR_STANDARD_BT709)
            format.setInteger(MediaFormat.KEY_COLOR_TRANSFER, MediaFormat.COLOR_TRANSFER_SDR_VIDEO)
            format.setInteger(MediaFormat.KEY_COLOR_RANGE, MediaFormat.COLOR_RANGE_LIMITED)
        }
        return format
    }
}
