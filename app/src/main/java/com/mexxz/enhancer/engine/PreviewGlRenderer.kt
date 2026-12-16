package com.mexxz.enhancer.engine

import android.graphics.SurfaceTexture
import android.opengl.GLES11Ext
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.view.Surface
import com.mexxz.enhancer.model.CompareMode
import com.mexxz.enhancer.model.EnhancementSliders
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

class PreviewGlRenderer(
    private val onSurfaceReady: (Surface) -> Unit,
    private val onFrameAvailableCallback: () -> Unit
) : GLSurfaceView.Renderer {

    @Volatile var compareMode: CompareMode = CompareMode.SPLIT
    @Volatile var splitPos: Float = 0.5f
    @Volatile var enhancementsEnabled: Boolean = true
    @Volatile var sliders: EnhancementSliders = EnhancementSliders.AUTO_PRESET
    @Volatile var contrast: Float = 1.0f
    @Volatile var saturation: Float = 1.0f
    @Volatile var hdrPreview: Boolean = false
    @Volatile var videoAspect: Float = 16f / 9f
    @Volatile var cropScaleX: Float = 1f
    @Volatile var cropScaleY: Float = 1f

    private var viewW = 1
    private var viewH = 1
    private var program = 0
    private var oesTexId = 0
    private var surfaceTexture: SurfaceTexture? = null
    private var surface: Surface? = null
    private val stMatrix = FloatArray(16)

    private var uTexMatrixLoc = -1
    private var uCropScaleLoc = -1
    private var uTexelSizeLoc = -1
    private var uSplitLoc = -1
    private var uModeLoc = -1
    private var uRecoverDetailsLoc = -1
    private var uRevertCompressionLoc = -1
    private var uSharpenLoc = -1
    private var uReduceNoiseLoc = -1
    private var uDeblurLoc = -1
    private var uDehaloLoc = -1
    private var uRecoverOriginalLoc = -1
    private var uContrastLoc = -1
    private var uSaturationLoc = -1
    private var uHdrLoc = -1

    private val quadBuf: FloatBuffer = ByteBuffer.allocateDirect(16 * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(
                floatArrayOf(
                    -1f, -1f, 0f, 0f,
                     1f, -1f, 1f, 0f,
                    -1f,  1f, 0f, 1f,
                     1f,  1f, 1f, 1f
                )
            )
            position(0)
        }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        program = buildProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        uTexMatrixLoc = GLES30.glGetUniformLocation(program, "uTexMatrix")
        uCropScaleLoc = GLES30.glGetUniformLocation(program, "uCropScale")
        uTexelSizeLoc = GLES30.glGetUniformLocation(program, "uTexelSize")
        uSplitLoc = GLES30.glGetUniformLocation(program, "uSplit")
        uModeLoc = GLES30.glGetUniformLocation(program, "uMode")
        uRecoverDetailsLoc = GLES30.glGetUniformLocation(program, "uRecoverDetails")
        uRevertCompressionLoc = GLES30.glGetUniformLocation(program, "uRevertCompression")
        uSharpenLoc = GLES30.glGetUniformLocation(program, "uSharpen")
        uReduceNoiseLoc = GLES30.glGetUniformLocation(program, "uReduceNoise")
        uDeblurLoc = GLES30.glGetUniformLocation(program, "uDeblur")
        uDehaloLoc = GLES30.glGetUniformLocation(program, "uDehalo")
        uRecoverOriginalLoc = GLES30.glGetUniformLocation(program, "uRecoverOriginal")
        uContrastLoc = GLES30.glGetUniformLocation(program, "uContrast")
        uSaturationLoc = GLES30.glGetUniformLocation(program, "uSaturation")
        uHdrLoc = GLES30.glGetUniformLocation(program, "uHdr")

        val tex = IntArray(1)
        GLES30.glGenTextures(1, tex, 0)
        oesTexId = tex[0]
        GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTexId)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)

        val st = SurfaceTexture(oesTexId)
        st.setOnFrameAvailableListener { onFrameAvailableCallback() }
        surfaceTexture = st
        val surf = Surface(st)
        surface = surf
        onSurfaceReady(surf)
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewW = width.coerceAtLeast(1)
        viewH = height.coerceAtLeast(1)
        GLES30.glViewport(0, 0, viewW, viewH)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES30.glClearColor(0f, 0f, 0f, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)

        val st = surfaceTexture ?: return
        runCatching {
            st.updateTexImage()
            st.getTransformMatrix(stMatrix)
        }

        val viewAspect = viewW.toFloat() / viewH.toFloat()
        val safeVideoAspect = videoAspect.coerceIn(0.2f, 5.0f)
        var sx = 1f
        var sy = 1f
        if (kotlin.math.abs(safeVideoAspect - viewAspect) > 0.015f) {
            if (safeVideoAspect > viewAspect) {
                sy = viewAspect / safeVideoAspect
            } else {
                sx = safeVideoAspect / viewAspect
            }
        }
        quadBuf.put(0, -sx); quadBuf.put(1, -sy)
        quadBuf.put(4,  sx); quadBuf.put(5, -sy)
        quadBuf.put(8, -sx); quadBuf.put(9,  sy)
        quadBuf.put(12, sx); quadBuf.put(13, sy)

        GLES30.glUseProgram(program)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTexId)

        GLES30.glUniformMatrix4fv(uTexMatrixLoc, 1, false, stMatrix, 0)
        GLES30.glUniform2f(uCropScaleLoc, cropScaleX.coerceIn(0.2f, 1f), cropScaleY.coerceIn(0.2f, 1f))
        GLES30.glUniform2f(uTexelSizeLoc, 1f / viewW.toFloat(), 1f / viewH.toFloat())
        GLES30.glUniform1f(uSplitLoc, splitPos.coerceIn(0f, 1f))
        GLES30.glUniform1i(
            uModeLoc,
            when (compareMode) {
                CompareMode.SPLIT -> 0
                CompareMode.ORIGINAL -> 1
                CompareMode.ENHANCED -> 2
            }
        )

        val sl = sliders
        val active = enhancementsEnabled
        GLES30.glUniform1f(uRecoverDetailsLoc, if (active) sl.recoverDetails / 100f else 0f)
        GLES30.glUniform1f(uRevertCompressionLoc, if (active) sl.revertCompression / 100f else 0f)
        GLES30.glUniform1f(uSharpenLoc, if (active) sl.sharpen / 100f else 0f)
        GLES30.glUniform1f(uReduceNoiseLoc, if (active) sl.reduceNoise / 100f else 0f)
        GLES30.glUniform1f(uDeblurLoc, if (active) sl.deblur / 100f else 0f)
        GLES30.glUniform1f(uDehaloLoc, if (active) sl.dehalo / 100f else 0f)
        GLES30.glUniform1f(uRecoverOriginalLoc, if (active) sl.recoverOriginal / 100f else 0f)
        GLES30.glUniform1f(uContrastLoc, if (active) contrast else 1.0f)
        GLES30.glUniform1f(uSaturationLoc, if (active) saturation else 1.0f)
        GLES30.glUniform1f(uHdrLoc, if (hdrPreview && active) 1f else 0f)

        quadBuf.position(0)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 16, quadBuf)

        quadBuf.position(2)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, 16, quadBuf)

        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
        GLES30.glDisableVertexAttribArray(0)
        GLES30.glDisableVertexAttribArray(1)
    }

    fun release() {
        runCatching { surface?.release() }
        runCatching { surfaceTexture?.release() }
    }

    private fun buildProgram(vs: String, fs: String): Int {
        val v = compileShader(GLES30.GL_VERTEX_SHADER, vs)
        val f = compileShader(GLES30.GL_FRAGMENT_SHADER, fs)
        return GLES30.glCreateProgram().also { prog ->
            GLES30.glAttachShader(prog, v)
            GLES30.glAttachShader(prog, f)
            GLES30.glLinkProgram(prog)
            GLES30.glDeleteShader(v)
            GLES30.glDeleteShader(f)
        }
    }

    private fun compileShader(type: Int, src: String): Int {
        return GLES30.glCreateShader(type).also { s ->
            GLES30.glShaderSource(s, src)
            GLES30.glCompileShader(s)
        }
    }

    companion object {
        private const val VERTEX_SHADER = """#version 300 es
layout(location = 0) in vec2 aPos;
layout(location = 1) in vec2 aUv;
uniform mat4 uTexMatrix;
uniform vec2 uCropScale;
out vec2 vUv;
out float vScreenX;
void main() {
    gl_Position = vec4(aPos, 0.0, 1.0);
    vec2 centeredUv = (aUv - 0.5) * uCropScale + 0.5;
    vUv = (uTexMatrix * vec4(centeredUv, 0.0, 1.0)).xy;
    vScreenX = aPos.x * 0.5 + 0.5;
}
"""

        private const val FRAGMENT_SHADER = """#version 300 es
#extension GL_OES_EGL_image_external_essl3 : require
precision mediump float;
uniform samplerExternalOES uTex;
uniform vec2 uTexelSize;
uniform float uSplit;
uniform int uMode;
uniform float uRecoverDetails;
uniform float uRevertCompression;
uniform float uSharpen;
uniform float uReduceNoise;
uniform float uDeblur;
uniform float uDehalo;
uniform float uRecoverOriginal;
uniform float uContrast;
uniform float uSaturation;
uniform float uHdr;
in vec2 vUv;
in float vScreenX;
out vec4 fragColor;

void main() {
    vec3 orig = texture(uTex, vUv).rgb;
    bool showEnhanced = (uMode == 2) || (uMode == 0 && vScreenX >= uSplit);
    if (!showEnhanced) {
        fragColor = vec4(orig, 1.0);
        return;
    }

    vec2 tx = uTexelSize * 1.15;
    vec3 l = texture(uTex, vUv - vec2(tx.x, 0.0)).rgb;
    vec3 r = texture(uTex, vUv + vec2(tx.x, 0.0)).rgb;
    vec3 u = texture(uTex, vUv - vec2(0.0, tx.y)).rgb;
    vec3 d = texture(uTex, vUv + vec2(0.0, tx.y)).rgb;
    vec3 tl = texture(uTex, vUv + vec2(-tx.x, -tx.y)).rgb;
    vec3 tr = texture(uTex, vUv + vec2(tx.x, -tx.y)).rgb;
    vec3 bl = texture(uTex, vUv + vec2(-tx.x, tx.y)).rgb;
    vec3 br = texture(uTex, vUv + vec2(tx.x, tx.y)).rgb;

    vec3 avg4 = 0.25 * (l + r + u + d);
    vec3 avg8 = 0.125 * (l + r + u + d + tl + tr + bl + br);

    // 1) Revert compression (deblock/deband) + Reduce Noise via bilateral flatness weight
    float edgeMag = length(abs(l - r) + abs(u - d));
    float flatWeight = exp(-edgeMag * 12.0);
    vec3 work = mix(orig, avg8, clamp((uRevertCompression * 0.42 + uReduceNoise * 0.55) * flatWeight, 0.0, 0.72));

    // 2) Recover Details + Deblur + Sharpen (multi-scale crisp detail)
    vec3 fineHigh = work - avg4;
    vec3 coarseHigh = work - avg8;
    float edgeGuard = clamp(edgeMag * 1.4 + 0.35, 0.35, 1.25);
    vec3 enh = work
        + fineHigh * (uSharpen * 0.85 + uDeblur * 0.65) * edgeGuard
        + coarseHigh * (uRecoverDetails * 0.55);

    // 3) Dehalo local neighborhood clamp
    if (uDehalo > 0.001) {
        vec3 mn = min(min(l, r), min(u, d));
        vec3 mx = max(max(l, r), max(u, d));
        enh = mix(enh, clamp(enh, mn, mx), uDehalo * 0.90);
    }

    // 4) Recover Original blend
    enh = mix(enh, orig, clamp(uRecoverOriginal * 0.85, 0.0, 0.90));

    // 5) Color grade + HDR10 curve preview
    float luma = dot(enh, vec3(0.2126, 0.7152, 0.0722));
    enh = mix(vec3(luma), enh, uSaturation);
    enh = (enh - 0.5) * uContrast + 0.5;
    if (uHdr > 0.5) {
        enh = pow(clamp(enh, 0.0, 1.0), vec3(0.88)) * 1.04;
    }

    fragColor = vec4(clamp(enh, 0.0, 1.0), 1.0);
}
"""
    }
}
