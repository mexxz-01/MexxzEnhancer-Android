package com.mexxz.enhancer.engine

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.SystemClock
import android.provider.MediaStore
import com.mexxz.enhancer.app.DiagnosticsExporter
import com.mexxz.enhancer.app.FormatPresets
import com.mexxz.enhancer.model.ContainerFormat
import com.mexxz.enhancer.model.EnhancementSliders
import com.mexxz.enhancer.model.JobProgress
import com.mexxz.enhancer.model.OutputFormatPreset
import com.mexxz.enhancer.model.QualityMode
import com.mexxz.enhancer.model.ScaleAspectMode
import com.mexxz.enhancer.model.StageTimesSummary
import com.mexxz.enhancer.model.UpscaleTarget
import com.mexxz.enhancer.model.VideoQueueItem
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.max
import kotlin.math.roundToInt

data class PipelineRequest(
    val item: VideoQueueItem,
    val upscaleTarget: UpscaleTarget,
    val aspectMode: ScaleAspectMode = ScaleAspectMode.SOURCE,
    val quality: QualityMode,
    val interpEnabled: Boolean,
    val interpMultiplier: Int,
    val enhancementsEnabled: Boolean,
    val sliders: EnhancementSliders,
    val contrast: Float,
    val saturation: Float,
    val sdrToHdr: Boolean,
    val outputPreset: OutputFormatPreset,
    val container: ContainerFormat,
    val bitrateMbps: Float?,
    val copyAudio: Boolean,
    val modelPath: String?
)

class VideoPipeline(
    private val context: Context,
    private val cancelled: AtomicBoolean,
    private val paused: AtomicBoolean,
    private val onProgress: (JobProgress) -> Unit
) {

    fun execute(req: PipelineRequest): JobProgress {
        val startMs = SystemClock.elapsedRealtime()
        val rotation = ((req.item.rotationDegrees % 360) + 360) % 360
        val swapSides = rotation == 90 || rotation == 270
        val (dispOutW, dispOutH) = FormatPresets.computeTargetDimensions(req.item.width, req.item.height, req.upscaleTarget, req.aspectMode)
        val dispCrop = FormatPresets.computeCropRect(req.item.width, req.item.height, req.aspectMode)
        val outW = if (swapSides) dispOutH else dispOutW
        val outH = if (swapSides) dispOutW else dispOutH
        val outFps = if (req.interpEnabled) req.item.fps * req.interpMultiplier else req.item.fps
        val totalOutFrames = if (req.interpEnabled) {
            req.item.estimatedFrames * req.interpMultiplier
        } else {
            req.item.estimatedFrames
        }
        val trimStartUs = req.item.trimStartMs.coerceAtLeast(0L) * 1000L
        val trimEndUs = req.item.trimEndMs.coerceAtLeast(req.item.trimStartMs + 200L) * 1000L
        val hasTrim = req.item.trimStartMs > 0L || req.item.trimEndMs < req.item.durationMs

        val runner = if (req.modelPath != null && !req.modelPath.startsWith("builtin://")) {
            onProgress(
                JobProgress(
                    running = true,
                    phase = "Loading Model",
                    detail = File(req.modelPath).name,
                    framesTotal = totalOutFrames
                )
            )
            OnnxSessionManager.open(req.modelPath, req.quality)
        } else {
            null
        }

        val tempOut = File(context.cacheDir, "export_${System.currentTimeMillis()}.${req.container.ext}")
        var extractor: MediaExtractor? = null
        var decoder: MediaCodec? = null
        var encoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var bridgeSessionHandle = 0L

        var decodeNs = 0L
        var enhanceNs = 0L
        var interpNs = 0L
        var encodeNs = 0L
        var framesWritten = 0

        try {
            extractor = MediaExtractor().apply { setDataSource(context, req.item.uri, null) }
            var videoTrack = -1
            var audioTrack = -1
            var videoFormat: MediaFormat? = null
            var audioFormat: MediaFormat? = null

            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (videoTrack < 0 && mime.startsWith("video/")) {
                    videoTrack = i
                    videoFormat = fmt
                } else if (audioTrack < 0 && mime.startsWith("audio/") && req.copyAudio) {
                    audioTrack = i
                    audioFormat = fmt
                }
            }

            if (videoTrack < 0 || videoFormat == null) {
                throw IllegalStateException("No video track found in source")
            }

            val rawW = FormatPresets.even(
                if (videoFormat.containsKey(MediaFormat.KEY_WIDTH)) videoFormat.getInteger(MediaFormat.KEY_WIDTH)
                else req.item.codedWidth
            )
            val rawH = FormatPresets.even(
                if (videoFormat.containsKey(MediaFormat.KEY_HEIGHT)) videoFormat.getInteger(MediaFormat.KEY_HEIGHT)
                else req.item.codedHeight
            )
            val srcW = FormatPresets.even(if (swapSides) dispCrop[3] else dispCrop[2]).coerceIn(2, rawW)
            val srcH = FormatPresets.even(if (swapSides) dispCrop[2] else dispCrop[3]).coerceIn(2, rawH)
            val needCrop = (srcW != rawW || srcH != rawH)
            val cropX = ((rawW - srcW) / 2) and 1.inv()
            val cropY = ((rawH - srcH) / 2) and 1.inv()

            val inMime = videoFormat.getString(MediaFormat.KEY_MIME)!!
            val encFormat = FormatPresets.buildEncoderFormat(
                width = outW,
                height = outH,
                fps = outFps,
                preset = req.outputPreset,
                hdr = req.sdrToHdr,
                userBitrateMbps = req.bitrateMbps
            )

            decoder = MediaCodec.createDecoderByType(inMime).apply {
                configure(videoFormat, null, null, 0)
                start()
            }
            encoder = createEncoderWithFallback(req.outputPreset, encFormat).apply {
                start()
            }

            val muxerFmt = if (req.container == ContainerFormat.MP4) {
                MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4
            } else {
                MediaMuxer.OutputFormat.MUXER_OUTPUT_WEBM
            }
            val activeMuxer = MediaMuxer(tempOut.absolutePath, muxerFmt)
            if (rotation != 0) {
                runCatching { activeMuxer.setOrientationHint(rotation) }
            }
            muxer = activeMuxer
            var muxVideoTrack = -1
            var muxAudioTrack = -1

            extractor.selectTrack(videoTrack)
            if (trimStartUs > 0L) {
                extractor.seekTo(trimStartUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            }

            val rawBuf = ByteBuffer.allocateDirect(rawW * rawH * 4).order(ByteOrder.nativeOrder())
            val srcBuf = ByteBuffer.allocateDirect(srcW * srcH * 4).order(ByteOrder.nativeOrder())
            val prevSrcBuf = ByteBuffer.allocateDirect(srcW * srcH * 4).order(ByteOrder.nativeOrder())
            val outBuf = ByteBuffer.allocateDirect(outW * outH * 4).order(ByteOrder.nativeOrder())
            var prevOutBuf: ByteBuffer? = null
            val interpOutBuf = if (req.interpEnabled) {
                ByteBuffer.allocateDirect(outW * outH * 4).order(ByteOrder.nativeOrder())
            } else null
            val resizedOrigBuf = if (req.enhancementsEnabled && req.sliders.recoverOriginal > 0) {
                ByteBuffer.allocateDirect(outW * outH * 4).order(ByteOrder.nativeOrder())
            } else null

            val sliderArr = if (req.enhancementsEnabled) {
                req.sliders.toNormalizedFloatArray()
            } else {
                EnhancementSliders.ZERO.toNormalizedFloatArray()
            }

            if (runner == null) {
                bridgeSessionHandle = NativeBridge.bridgeCreateSession()
                NativeBridge.bridgeConfigureSession(
                    bridgeSessionHandle,
                    srcW, srcH, outW, outH,
                    0.12f,
                    req.enhancementsEnabled
                )
                NativeBridge.bridgeUpdateParams(
                    bridgeSessionHandle,
                    sliderArr,
                    req.contrast,
                    req.saturation,
                    req.sdrToHdr,
                    req.enhancementsEnabled
                )
            }

            val decInfo = MediaCodec.BufferInfo()
            val encInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var decodeDone = false
            var hasPrev = false
            val frameDurationUs = (1_000_000.0 / outFps.coerceAtLeast(1f)).toLong()
            var outPtsUs = 0L

            fun drainEncoder(endOfStream: Boolean) {
                if (endOfStream) {
                    val idx = encoder.dequeueInputBuffer(10_000)
                    if (idx >= 0) {
                        encoder.queueInputBuffer(idx, 0, 0, outPtsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                    }
                }
                while (true) {
                    val outIdx = encoder.dequeueOutputBuffer(encInfo, 5_000)
                    if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER) {
                        if (!endOfStream) break
                    } else if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        muxVideoTrack = activeMuxer.addTrack(encoder.outputFormat)
                        if (audioTrack >= 0 && audioFormat != null && req.container == ContainerFormat.MP4) {
                            muxAudioTrack = runCatching { activeMuxer.addTrack(audioFormat) }.getOrDefault(-1)
                        }
                        activeMuxer.start()
                        muxerStarted = true
                    } else if (outIdx >= 0) {
                        val encoded = encoder.getOutputBuffer(outIdx)
                        if (encoded != null && encInfo.size > 0 &&
                            (encInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && muxerStarted
                        ) {
                            encoded.position(encInfo.offset)
                            encoded.limit(encInfo.offset + encInfo.size)
                            activeMuxer.writeSampleData(muxVideoTrack, encoded, encInfo)
                        }
                        encoder.releaseOutputBuffer(outIdx, false)
                        if ((encInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                    }
                }
            }

            fun feedEncoderFrame(rgbaFrame: ByteBuffer) {
                val t0 = System.nanoTime()
                while (!cancelled.get()) {
                    val idx = encoder.dequeueInputBuffer(10_000)
                    if (idx >= 0) {
                        val img = encoder.getInputImage(idx)
                        if (img != null && img.planes.size >= 3) {
                            NativeBridge.rgbaToYuv420(
                                rgbaFrame, outW, outH,
                                img.planes[0].buffer, img.planes[0].rowStride,
                                img.planes[1].buffer, img.planes[1].rowStride, img.planes[1].pixelStride,
                                img.planes[2].buffer, img.planes[2].rowStride, img.planes[2].pixelStride
                            )
                            val approxBytes = outW * outH * 3 / 2
                            encoder.queueInputBuffer(idx, 0, approxBytes, outPtsUs, 0)
                            outPtsUs += frameDurationUs
                        } else {
                            val buf = encoder.getInputBuffer(idx)
                            if (buf != null) {
                                NativeBridge.rgbaToYuv420(
                                    rgbaFrame, outW, outH,
                                    buf, outW,
                                    buf, outW / 2, 1,
                                    buf, outW / 2, 1
                                )
                                encoder.queueInputBuffer(idx, 0, outW * outH * 3 / 2, outPtsUs, 0)
                                outPtsUs += frameDurationUs
                            }
                        }
                        break
                    }
                    drainEncoder(false)
                }
                drainEncoder(false)
                encodeNs += (System.nanoTime() - t0)
                framesWritten++
            }

            while (!decodeDone && !cancelled.get()) {
                while (paused.get() && !cancelled.get()) {
                    Thread.sleep(80)
                }
                if (cancelled.get()) break

                val td0 = System.nanoTime()
                if (!inputDone) {
                    val inIdx = decoder.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val inBuf = decoder.getInputBuffer(inIdx)!!
                        val sampleSize = extractor.readSampleData(inBuf, 0)
                        if (sampleSize < 0) {
                            decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            decoder.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }

                val outIdx = decoder.dequeueOutputBuffer(decInfo, 10_000)
                if (outIdx >= 0) {
                    if ((decInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        decodeDone = true
                    }
                    val img = decoder.getOutputImage(outIdx)
                    val ptsUs = decInfo.presentationTimeUs
                    if (hasTrim && ptsUs > trimEndUs && decInfo.size > 0) {
                        decoder.releaseOutputBuffer(outIdx, false)
                        decodeDone = true
                    } else if (hasTrim && ptsUs < trimStartUs && decInfo.size > 0) {
                        decoder.releaseOutputBuffer(outIdx, false)
                    } else if (img != null && img.planes.size >= 3 && decInfo.size > 0) {
                        if (needCrop) {
                            rawBuf.clear()
                            NativeBridge.yuv420ToRgba(
                                img.planes[0].buffer, img.planes[0].rowStride,
                                img.planes[1].buffer, img.planes[1].rowStride, img.planes[1].pixelStride,
                                img.planes[2].buffer, img.planes[2].rowStride, img.planes[2].pixelStride,
                                rawW, rawH,
                                rawBuf
                            )
                            srcBuf.clear()
                            NativeBridge.cropRgba(rawBuf, rawW, rawH, cropX, cropY, srcW, srcH, srcBuf)
                        } else {
                            srcBuf.clear()
                            NativeBridge.yuv420ToRgba(
                                img.planes[0].buffer, img.planes[0].rowStride,
                                img.planes[1].buffer, img.planes[1].rowStride, img.planes[1].pixelStride,
                                img.planes[2].buffer, img.planes[2].rowStride, img.planes[2].pixelStride,
                                rawW, rawH,
                                srcBuf
                            )
                        }
                        decodeNs += (System.nanoTime() - td0)
                        decoder.releaseOutputBuffer(outIdx, false)

                        val te0 = System.nanoTime()
                        val cut = if (runner == null && bridgeSessionHandle != 0L) {
                            NativeBridge.bridgeProcessFrame(
                                bridgeSessionHandle,
                                srcBuf,
                                if (hasPrev) prevSrcBuf else null,
                                outBuf
                            )
                        } else {
                            val isCut = hasPrev && NativeBridge.isSceneCut(prevSrcBuf, srcBuf, srcW, srcH)
                            enhanceFrame(
                                runner = runner,
                                currSrc = srcBuf,
                                prevSrc = if (hasPrev && !isCut) prevSrcBuf else null,
                                srcW = srcW,
                                srcH = srcH,
                                outW = outW,
                                outH = outH,
                                enhancementsEnabled = req.enhancementsEnabled,
                                sliders = sliderArr,
                                contrast = req.contrast,
                                saturation = req.saturation,
                                sdrToHdr = req.sdrToHdr,
                                resizedOrigBuf = resizedOrigBuf,
                                outRgba = outBuf
                            )
                            isCut
                        }
                        enhanceNs += (System.nanoTime() - te0)

                        if (req.interpEnabled && prevOutBuf != null && interpOutBuf != null) {
                            val ti0 = System.nanoTime()
                            val factor = req.interpMultiplier.coerceIn(2, 4)
                            for (slot in 1 until factor) {
                                if (cancelled.get()) break
                                val alpha = slot.toFloat() / factor.toFloat()
                                NativeBridge.interpolateFrameRgba(
                                    prevOutBuf, outBuf, outW, outH, alpha, cut, interpOutBuf
                                )
                                feedEncoderFrame(interpOutBuf)
                            }
                            interpNs += (System.nanoTime() - ti0)
                        }

                        if (!cancelled.get()) {
                            feedEncoderFrame(outBuf)
                        }

                        if (prevOutBuf == null && req.interpEnabled) {
                            prevOutBuf = ByteBuffer.allocateDirect(outW * outH * 4).order(ByteOrder.nativeOrder())
                        }
                        if (prevOutBuf != null) {
                            outBuf.rewind()
                            prevOutBuf.clear()
                            prevOutBuf.put(outBuf)
                            prevOutBuf.flip()
                            outBuf.rewind()
                        }

                        srcBuf.rewind()
                        prevSrcBuf.clear()
                        prevSrcBuf.put(srcBuf)
                        prevSrcBuf.flip()
                        srcBuf.rewind()
                        hasPrev = true

                        val elapsedSec = max(0.1f, (SystemClock.elapsedRealtime() - startMs) / 1000f)
                        val curFps = framesWritten / elapsedSec
                        val eta = if (curFps > 0.05f && totalOutFrames > framesWritten) {
                            ((totalOutFrames - framesWritten) / curFps).roundToInt().toLong()
                        } else 0L

                        onProgress(
                            JobProgress(
                                running = true,
                                paused = paused.get(),
                                phase = if (req.interpEnabled) "Enhancing + Frame Gen" else "Enhancing",
                                detail = "${dispOutW}×${dispOutH} · ${runner?.activeProvider ?: "Adreno/NEON"}",
                                framesDone = framesWritten,
                                framesTotal = max(totalOutFrames, framesWritten),
                                fps = curFps,
                                etaSeconds = eta,
                                stageTimes = buildStages(framesWritten, decodeNs, enhanceNs, interpNs, encodeNs)
                            )
                        )
                    } else {
                        decoder.releaseOutputBuffer(outIdx, false)
                    }
                } else {
                    decodeNs += (System.nanoTime() - td0)
                }
            }

            if (!cancelled.get()) {
                drainEncoder(true)
            }

            if (!cancelled.get() && muxerStarted && muxAudioTrack >= 0) {
                extractor.unselectTrack(videoTrack)
                extractor.selectTrack(audioTrack)
                extractor.seekTo(trimStartUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                val audioBuf = ByteBuffer.allocate(256 * 1024)
                val audioInfo = MediaCodec.BufferInfo()
                while (!cancelled.get()) {
                    val sz = extractor.readSampleData(audioBuf, 0)
                    if (sz < 0) break
                    val sampleUs = extractor.sampleTime
                    if (hasTrim && sampleUs > trimEndUs) break
                    if (!hasTrim || sampleUs >= trimStartUs) {
                        audioInfo.offset = 0
                        audioInfo.size = sz
                        audioInfo.presentationTimeUs = (sampleUs - trimStartUs).coerceAtLeast(0L)
                        audioInfo.flags = extractor.sampleFlags
                        activeMuxer.writeSampleData(muxAudioTrack, audioBuf, audioInfo)
                    }
                    extractor.advance()
                }
            }

            runCatching { if (muxerStarted) activeMuxer.stop() }
            runCatching { activeMuxer.release() }
            muxer = null

            if (cancelled.get()) {
                tempOut.delete()
                return JobProgress(
                    running = false,
                    cancelled = true,
                    phase = "Cancelled",
                    framesDone = framesWritten,
                    framesTotal = totalOutFrames
                )
            }

            val savedUri = publishToMediaStore(tempOut, req.item.name, req.container)
            tempOut.delete()

            val elapsedSec = max(0.1f, (SystemClock.elapsedRealtime() - startMs) / 1000f)
            return JobProgress(
                running = false,
                phase = "Completed",
                detail = "Saved to Movies/MexxzEnhancer",
                framesDone = framesWritten,
                framesTotal = framesWritten,
                fps = framesWritten / elapsedSec,
                etaSeconds = 0L,
                outputUri = savedUri,
                outputDisplayPath = "Movies/MexxzEnhancer",
                stageTimes = buildStages(framesWritten, decodeNs, enhanceNs, interpNs, encodeNs)
            )
        } catch (t: Throwable) {
            DiagnosticsExporter.log("pipeline", "Export failed: ${t.message}")
            tempOut.delete()
            return JobProgress(
                running = false,
                phase = "Error",
                error = t.message ?: "Unknown pipeline error",
                framesDone = framesWritten,
                framesTotal = totalOutFrames
            )
        } finally {
            if (bridgeSessionHandle != 0L) {
                runCatching { NativeBridge.bridgeDestroySession(bridgeSessionHandle) }
                bridgeSessionHandle = 0L
            }
            runCatching { runner?.close() }
            runCatching { decoder?.stop(); decoder?.release() }
            runCatching { encoder?.stop(); encoder?.release() }
            runCatching { if (muxerStarted) muxer?.stop(); muxer?.release() }
            runCatching { extractor?.release() }
        }
    }

    private fun createEncoderWithFallback(preset: OutputFormatPreset, fmt: MediaFormat): MediaCodec {
        return try {
            MediaCodec.createEncoderByType(preset.mimeType).apply {
                configure(fmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            }
        } catch (e: Throwable) {
            DiagnosticsExporter.log("codec", "Primary encoder ${preset.label} failed (${e.message}), falling back to H.264")
            val fallbackFmt = FormatPresets.buildEncoderFormat(
                fmt.getInteger(MediaFormat.KEY_WIDTH),
                fmt.getInteger(MediaFormat.KEY_HEIGHT),
                fmt.getFloat(MediaFormat.KEY_FRAME_RATE),
                OutputFormatPreset.H264_HIGH_HW,
                false,
                null
            )
            MediaCodec.createEncoderByType("video/avc").apply {
                configure(fallbackFmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            }
        }
    }

    private fun enhanceFrame(
        runner: OnnxModelRunner?,
        currSrc: ByteBuffer,
        prevSrc: ByteBuffer?,
        srcW: Int,
        srcH: Int,
        outW: Int,
        outH: Int,
        enhancementsEnabled: Boolean,
        sliders: FloatArray,
        contrast: Float,
        saturation: Float,
        sdrToHdr: Boolean,
        resizedOrigBuf: ByteBuffer?,
        outRgba: ByteBuffer
    ) {
        if (resizedOrigBuf != null) {
            NativeBridge.bicubicResizeRgba(currSrc, srcW, srcH, resizedOrigBuf, outW, outH)
        }

        if (runner == null || !enhancementsEnabled) {
            NativeBridge.bicubicResizeRgba(currSrc, srcW, srcH, outRgba, outW, outH)
            if (enhancementsEnabled) {
                NativeBridge.applyEnhancementPost(resizedOrigBuf, outRgba, outW, outH, sliders, contrast, saturation, sdrToHdr)
            }
            return
        }

        val tw = runner.tileW
        val th = runner.tileH
        val overlap = 16
        val xs = NativeBridge.computeTileGrid(srcW, tw, overlap)
        val ys = NativeBridge.computeTileGrid(srcH, th, overlap)
        val scaleGuess = max(1, (outW.toFloat() / srcW.toFloat()).roundToInt())

        val accumRgb = ByteBuffer.allocateDirect(outW * outH * 3 * 4).order(ByteOrder.nativeOrder())
        val accumW = ByteBuffer.allocateDirect(outW * outH * 4).order(ByteOrder.nativeOrder())
        runner.ensureInputBuffer(runner.inputChannels, th, tw)
        val inByteBuf = runner.getInputByteBuffer()

        for (y0 in ys) {
            for (x0 in xs) {
                NativeBridge.packTileNchw(
                    currSrc, prevSrc, srcW, srcH,
                    x0, y0, tw, th,
                    runner.inputChannels, sliders, contrast, saturation, sdrToHdr,
                    inByteBuf
                )
                val (tileFb, outDims) = runner.runTile(th, tw)
                val outTw = outDims[0]
                val outTh = outDims[1]
                val tileScale = max(1, outTw / tw)
                val tileBytes = ByteBuffer.allocateDirect(tileFb.capacity() * 4).order(ByteOrder.nativeOrder())
                tileBytes.asFloatBuffer().put(tileFb)
                NativeBridge.blendTileNchw(
                    tileBytes, outTw, outTh,
                    x0 * tileScale, y0 * tileScale,
                    outW, outH, overlap * tileScale,
                    accumRgb, accumW
                )
            }
        }

        val modelOutW = srcW * scaleGuess
        val modelOutH = srcH * scaleGuess
        if (modelOutW == outW && modelOutH == outH) {
            NativeBridge.finalizeAccumRgba(accumRgb, accumW, outW, outH, outRgba)
        } else {
            val tmp = ByteBuffer.allocateDirect(outW * outH * 4).order(ByteOrder.nativeOrder())
            NativeBridge.finalizeAccumRgba(accumRgb, accumW, outW, outH, tmp)
            NativeBridge.bicubicResizeRgba(tmp, outW, outH, outRgba, outW, outH)
        }

        NativeBridge.applyEnhancementPost(resizedOrigBuf, outRgba, outW, outH, sliders, contrast, saturation, sdrToHdr)
    }

    private fun buildStages(
        frames: Int,
        decNs: Long,
        enhNs: Long,
        intNs: Long,
        encNs: Long
    ): StageTimesSummary {
        val f = max(1, frames).toDouble()
        val d = decNs / 1e6 / f
        val e = enhNs / 1e6 / f
        val i = intNs / 1e6 / f
        val c = encNs / 1e6 / f
        val total = max(1e-6, d + e + i + c)
        val bottleneck = when {
            (e + i) / total > 0.65 -> "ai-engine"
            c / total > 0.50 -> "encode"
            d / total > 0.45 -> "decode"
            else -> "balanced"
        }
        return StageTimesSummary(d, e, i, c, bottleneck)
    }

    private fun publishToMediaStore(
        srcFile: File,
        origName: String,
        container: ContainerFormat
    ): Uri? {
        val base = origName.substringBeforeLast('.')
        val outName = "${base}_mexxz_${System.currentTimeMillis()}.${container.ext}"
        val mime = if (container == ContainerFormat.MP4) "video/mp4" else "video/x-matroska"

        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, outName)
            put(MediaStore.Video.Media.MIME_TYPE, mime)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/MexxzEnhancer")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        resolver.openOutputStream(uri)?.use { out ->
            FileInputStream(srcFile).use { inp -> inp.copyTo(out, 64 * 1024) }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Video.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
        return uri
    }
}
