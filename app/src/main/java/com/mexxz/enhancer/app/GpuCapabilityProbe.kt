package com.mexxz.enhancer.app

import ai.onnxruntime.OrtEnvironment
import android.app.ActivityManager
import android.content.Context
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.os.Build
import com.mexxz.enhancer.model.GpuCapabilities

object GpuCapabilityProbe {

    fun probe(context: Context): GpuCapabilities {
        val soc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MODEL.ifBlank { Build.HARDWARE }
        } else {
            Build.HARDWARE
        }

        val (glRenderer, glVendor) = queryGlInfo()

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)

        val codecs = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
        val hwEncoders = mutableListOf<String>()
        var hevc10Bit = false
        var av1 = false

        for (info in codecs) {
            if (!info.isEncoder) continue
            val isHardware = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                info.isHardwareAccelerated
            } else {
                !info.name.startsWith("OMX.google.") && !info.name.startsWith("c2.android.")
            }
            for (type in info.supportedTypes) {
                if (type.equals("video/hevc", ignoreCase = true)) {
                    if (isHardware) hwEncoders += "${info.name} (HEVC)"
                    val caps = runCatching { info.getCapabilitiesForType(type) }.getOrNull()
                    if (caps != null && caps.profileLevels.any {
                            it.profile == MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10 ||
                                it.profile == MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10HDR10
                        }
                    ) {
                        hevc10Bit = true
                    }
                } else if (type.equals("video/avc", ignoreCase = true) && isHardware) {
                    hwEncoders += "${info.name} (H.264)"
                } else if (type.equals("video/av01", ignoreCase = true)) {
                    av1 = true
                    if (isHardware) hwEncoders += "${info.name} (AV1)"
                }
            }
        }

        val ortProviders = runCatching {
            OrtEnvironment.getAvailableProviders().map { it.name }
        }.getOrDefault(listOf("CPUExecutionProvider"))

        val recommended = when {
            ortProviders.any { it.contains("QNN", ignoreCase = true) } -> "Qualcomm QNN NPU"
            ortProviders.any { it.contains("NNAPI", ignoreCase = true) } -> "NNAPI · Adreno GLES3"
            glRenderer.contains("Adreno", ignoreCase = true) -> "Adreno GLES3 · ORT"
            else -> "ORT CPU / GLES3"
        }

        return GpuCapabilities(
            socModel = soc,
            glRenderer = glRenderer,
            glVendor = glVendor,
            totalRamBytes = memInfo.totalMem,
            availRamBytes = memInfo.availMem,
            hardwareEncoders = hwEncoders.distinct(),
            supportsHevc10Bit = hevc10Bit,
            supportsAv1 = av1,
            ortProviders = ortProviders,
            recommendedRuntime = recommended
        )
    }

    private fun queryGlInfo(): Pair<String, String> {
        var display: EGLDisplay = EGL14.EGL_NO_DISPLAY
        var context: EGLContext = EGL14.EGL_NO_CONTEXT
        var surface: EGLSurface = EGL14.EGL_NO_SURFACE
        return try {
            display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            val version = IntArray(2)
            if (!EGL14.eglInitialize(display, version, 0, version, 1)) {
                return "Unknown GPU" to "Unknown"
            }
            val cfgAttr = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val numCfg = IntArray(1)
            EGL14.eglChooseConfig(display, cfgAttr, 0, configs, 0, 1, numCfg, 0)
            val cfg = configs[0] ?: return "Unknown GPU" to "Unknown"
            surface = EGL14.eglCreatePbufferSurface(
                display, cfg, intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0
            )
            context = EGL14.eglCreateContext(
                display, cfg, EGL14.EGL_NO_CONTEXT,
                intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE), 0
            )
            EGL14.eglMakeCurrent(display, surface, surface, context)
            val renderer = GLES20.glGetString(GLES20.GL_RENDERER) ?: "Unknown GPU"
            val vendor = GLES20.glGetString(GLES20.GL_VENDOR) ?: "Unknown"
            renderer to vendor
        } catch (_: Throwable) {
            "Unknown GPU" to "Unknown"
        } finally {
            if (display != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
                if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
                EGL14.eglTerminate(display)
            }
        }
    }
}
