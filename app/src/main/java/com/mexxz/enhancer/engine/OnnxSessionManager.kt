package com.mexxz.enhancer.engine

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
import ai.onnxruntime.providers.NNAPIFlags
import com.mexxz.enhancer.app.DiagnosticsExporter
import com.mexxz.enhancer.model.QualityMode
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.EnumSet

class OnnxModelRunner(
    private val env: OrtEnvironment,
    val session: OrtSession,
    val inputName: String,
    val inputChannels: Int,
    val tileH: Int,
    val tileW: Int,
    val activeProvider: String
) : AutoCloseable {

    private var inBuf: ByteBuffer? = null
    private var inFloatBuf: FloatBuffer? = null

    fun ensureInputBuffer(channels: Int, th: Int, tw: Int): FloatBuffer {
        val neededFloats = channels * th * tw
        val neededBytes = neededFloats * 4
        val existing = inBuf
        if (existing != null && existing.capacity() >= neededBytes) {
            existing.clear()
            val fb = inFloatBuf!!
            fb.clear()
            return fb
        }
        val b = ByteBuffer.allocateDirect(neededBytes).order(ByteOrder.nativeOrder())
        inBuf = b
        val fb = b.asFloatBuffer()
        inFloatBuf = fb
        return fb
    }

    fun getInputByteBuffer(): ByteBuffer = inBuf!!

    fun runTile(th: Int, tw: Int): Pair<FloatBuffer, IntArray> {
        val fb = inFloatBuf ?: throw IllegalStateException("Input buffer not prepared")
        fb.position(0)
        val shape = longArrayOf(1L, inputChannels.toLong(), th.toLong(), tw.toLong())
        OnnxTensor.createTensor(env, fb, shape).use { inputTensor ->
            session.run(mapOf(inputName to inputTensor)).use { result ->
                val outTensor = result[0] as OnnxTensor
                val outShape = (outTensor.info as TensorInfo).shape
                val outH = outShape.getOrNull(2)?.toInt()?.takeIf { it > 0 } ?: th
                val outW = outShape.getOrNull(3)?.toInt()?.takeIf { it > 0 } ?: tw
                val outFb = outTensor.floatBuffer
                val copy = ByteBuffer.allocateDirect(outFb.remaining() * 4)
                    .order(ByteOrder.nativeOrder())
                    .asFloatBuffer()
                copy.put(outFb)
                copy.flip()
                return copy to intArrayOf(outW, outH)
            }
        }
    }

    override fun close() {
        runCatching { session.close() }
    }
}

object OnnxSessionManager {

    fun open(modelPath: String, quality: QualityMode): OnnxModelRunner? {
        val file = File(modelPath)
        if (!file.isFile) return null
        val env = OrtEnvironment.getEnvironment()
        val opts = OrtSession.SessionOptions().apply {
            setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            setIntraOpNumThreads(4)
        }

        var providerLabel = "CPU / XNNPACK"
        val tryNnapi = runCatching {
            val flags = if (quality == QualityMode.FAST) {
                EnumSet.of(NNAPIFlags.USE_FP16)
            } else {
                EnumSet.noneOf(NNAPIFlags::class.java)
            }
            opts.addNnapi(flags)
            providerLabel = if (quality == QualityMode.FAST) "NNAPI (FP16)" else "NNAPI (FP32)"
        }
        if (tryNnapi.isFailure) {
            DiagnosticsExporter.log("onnx", "NNAPI unavailable, falling back to CPU/XNNPACK: ${tryNnapi.exceptionOrNull()?.message}")
        }

        val session = try {
            env.createSession(file.absolutePath, opts)
        } catch (e: Throwable) {
            DiagnosticsExporter.log("onnx", "Session creation with $providerLabel failed (${e.message}), retrying CPU-only")
            val cpuOpts = OrtSession.SessionOptions().apply {
                setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
                setIntraOpNumThreads(4)
            }
            providerLabel = "CPU / XNNPACK"
            env.createSession(file.absolutePath, cpuOpts)
        }

        val entry = session.inputInfo.entries.firstOrNull() ?: return null
        val tInfo = entry.value.info as? TensorInfo ?: return null
        val shape = tInfo.shape
        val ch = shape.getOrNull(1)?.toInt()?.takeIf { it > 0 } ?: 3
        val th = shape.getOrNull(2)?.toInt()?.takeIf { it > 0 } ?: 256
        val tw = shape.getOrNull(3)?.toInt()?.takeIf { it > 0 } ?: 256

        DiagnosticsExporter.log("onnx", "Loaded ${file.name} [$providerLabel] shape=[1,$ch,$th,$tw]")
        return OnnxModelRunner(env, session, entry.key, ch, th, tw, providerLabel)
    }
}
