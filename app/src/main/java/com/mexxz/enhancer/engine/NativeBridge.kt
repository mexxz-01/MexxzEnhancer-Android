package com.mexxz.enhancer.engine

import java.nio.ByteBuffer

object NativeBridge {
    init {
        System.loadLibrary("mexxzengine")
    }

    external fun isSceneCut(
        prevRgba: ByteBuffer,
        currRgba: ByteBuffer,
        width: Int,
        height: Int,
        threshold: Float = 0.12f
    ): Boolean

    external fun analyzeFrameQuality(
        rgba: ByteBuffer,
        width: Int,
        height: Int
    ): IntArray

    external fun computeTileGrid(
        totalLen: Int,
        tileSize: Int,
        overlap: Int
    ): IntArray

    external fun bicubicResizeRgba(
        srcRgba: ByteBuffer,
        srcW: Int,
        srcH: Int,
        dstRgba: ByteBuffer,
        dstW: Int,
        dstH: Int
    )

    external fun packTileNchw(
        currRgba: ByteBuffer,
        prevRgba: ByteBuffer?,
        frameW: Int,
        frameH: Int,
        x0: Int,
        y0: Int,
        tw: Int,
        th: Int,
        channels: Int,
        sliders: FloatArray,
        contrast: Float,
        saturation: Float,
        hdr: Boolean,
        outFloatNchw: ByteBuffer
    )

    external fun blendTileNchw(
        tileFloatNchw: ByteBuffer,
        outTw: Int,
        outTh: Int,
        dstX0: Int,
        dstY0: Int,
        dstW: Int,
        dstH: Int,
        overlapOut: Int,
        accumRgb: ByteBuffer,
        accumW: ByteBuffer
    )

    external fun finalizeAccumRgba(
        accumRgb: ByteBuffer,
        accumW: ByteBuffer,
        dstW: Int,
        dstH: Int,
        outRgba: ByteBuffer
    )

    external fun applyEnhancementPost(
        origResizedRgba: ByteBuffer?,
        targetRgba: ByteBuffer,
        width: Int,
        height: Int,
        sliders: FloatArray,
        contrast: Float,
        saturation: Float,
        hdr: Boolean
    )

    external fun interpolateFrameRgba(
        frameARgba: ByteBuffer,
        frameBRgba: ByteBuffer,
        width: Int,
        height: Int,
        alpha: Float,
        isSceneCut: Boolean,
        outRgba: ByteBuffer
    )

    external fun yuv420ToRgba(
        yBuf: ByteBuffer, yRowStride: Int,
        uBuf: ByteBuffer, uRowStride: Int, uPixelStride: Int,
        vBuf: ByteBuffer, vRowStride: Int, vPixelStride: Int,
        width: Int, height: Int,
        outRgba: ByteBuffer
    )

    external fun rgbaToYuv420(
        rgbaBuf: ByteBuffer, width: Int, height: Int,
        yBuf: ByteBuffer, yRowStride: Int,
        uBuf: ByteBuffer, uRowStride: Int, uPixelStride: Int,
        vBuf: ByteBuffer, vRowStride: Int, vPixelStride: Int
    )

    external fun cropRgba(
        srcRgba: ByteBuffer, srcW: Int, srcH: Int,
        cropX: Int, cropY: Int, cropW: Int, cropH: Int,
        dstRgba: ByteBuffer
    )

    external fun bridgeCreateSession(): Long

    external fun bridgeConfigureSession(
        handle: Long,
        srcW: Int, srcH: Int, outW: Int, outH: Int,
        sceneCutThreshold: Float, enhancementsEnabled: Boolean
    )

    external fun bridgeUpdateParams(
        handle: Long,
        sliders: FloatArray,
        contrast: Float, saturation: Float, hdr: Boolean,
        enhancementsEnabled: Boolean
    )

    external fun bridgeProcessFrame(
        handle: Long,
        currSrcRgba: ByteBuffer,
        prevSrcRgba: ByteBuffer?,
        outRgba: ByteBuffer
    ): Boolean

    external fun bridgeDestroySession(handle: Long)
}
