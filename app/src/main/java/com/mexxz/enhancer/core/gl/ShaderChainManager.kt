package com.mexxz.enhancer.core.gl

import android.graphics.Bitmap
import android.opengl.GLES30
import android.opengl.GLUtils
import com.mexxz.enhancer.core.model.AdjustmentParams
import com.mexxz.enhancer.core.model.AiSmartParams
import com.mexxz.enhancer.core.model.LutFilterParams
import com.mexxz.enhancer.core.model.OverlayParams
import com.mexxz.enhancer.core.model.VfxParams
import com.mexxz.enhancer.model.CompareMode
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

data class ShaderUniformSnapshot(
    val adjustments: AdjustmentParams = AdjustmentParams.DEFAULT,
    val lut: LutFilterParams = LutFilterParams(),
    val vfx: VfxParams = VfxParams(),
    val ai: AiSmartParams = AiSmartParams(),
    val overlay: OverlayParams = OverlayParams(),
    val lutBitmap: Bitmap? = null,
    val lutVersion: Long = 0L,
    val maskBitmap: Bitmap? = null,
    val maskVersion: Long = 0L,
    val overlayBitmap: Bitmap? = null,
    val overlayVersion: Long = 0L,
    val compareMode: CompareMode = CompareMode.SPLIT,
    val splitPos: Float = 0.5f,
    val bypassToOriginal: Boolean = false
)

/**
 * Multi-pass OpenGL ES 3.0 rendering chain with ping-pong Framebuffer Objects (FBOs).
 * Shared identically between Media3 ExoPlayer live preview, Media3 Transformer export,
 * Photo GLSurfaceView preview, and offscreen EGL photo export.
 * All methods MUST run on the active GL thread.
 */
class ShaderChainManager {

    private var gradeProgram = 0
    private var bloomProgram = 0
    private var compositeProgram = 0

    private var fboA = 0
    private var texA = 0
    private var fboB = 0
    private var texB = 0
    private var allocW = 0
    private var allocH = 0

    private var lutTexId = 0
    private var uploadedLutVersion = -1L

    private var maskTexId = 0
    private var uploadedMaskVersion = -1L

    private var overlayTexId = 0
    private var uploadedOverlayVersion = -1L

    private var defaultWhiteTexId = 0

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

    fun ensureInitialized() {
        if (gradeProgram != 0) return
        gradeProgram = buildProgram(VERTEX_SHADER, PASS1_GRADE_LUT_AI_FS)
        bloomProgram = buildProgram(VERTEX_SHADER, PASS2_BLOOM_BLUR_FS)
        compositeProgram = buildProgram(VERTEX_SHADER, PASS3_COMPOSITE_VFX_FS)

        val fallback = IntArray(1)
        GLES30.glGenTextures(1, fallback, 0)
        defaultWhiteTexId = fallback[0]
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, defaultWhiteTexId)
        val onePx = ByteBuffer.allocateDirect(4).apply {
            put(byteArrayOf(0, 0, 0, 0))
            position(0)
        }
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA, 1, 1, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, onePx)
        setLinearClamp(defaultWhiteTexId)
    }

    private fun ensureFbos(w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        if (allocW == w && allocH == h && fboA != 0 && fboB != 0) return
        deleteFbos()

        val fbos = IntArray(2)
        val texs = IntArray(2)
        GLES30.glGenFramebuffers(2, fbos, 0)
        GLES30.glGenTextures(2, texs, 0)

        for (i in 0..1) {
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texs[i])
            GLES30.glTexImage2D(
                GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8,
                w, h, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null
            )
            setLinearClamp(texs[i])

            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbos[i])
            GLES30.glFramebufferTexture2D(
                GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0,
                GLES30.GL_TEXTURE_2D, texs[i], 0
            )
        }

        fboA = fbos[0]; texA = texs[0]
        fboB = fbos[1]; texB = texs[1]
        allocW = w; allocH = h
    }

    private fun syncAuxiliaryTextures(snap: ShaderUniformSnapshot) {
        if (snap.lutVersion != uploadedLutVersion) {
            uploadedLutVersion = snap.lutVersion
            lutTexId = uploadOrReuseBitmap(lutTexId, snap.lutBitmap)
        }
        if (snap.maskVersion != uploadedMaskVersion) {
            uploadedMaskVersion = snap.maskVersion
            maskTexId = uploadOrReuseBitmap(maskTexId, snap.maskBitmap)
        }
        if (snap.overlayVersion != uploadedOverlayVersion) {
            uploadedOverlayVersion = snap.overlayVersion
            overlayTexId = uploadOrReuseBitmap(overlayTexId, snap.overlayBitmap)
        }
    }

    private fun uploadOrReuseBitmap(existingTex: Int, bmp: Bitmap?): Int {
        if (bmp == null || bmp.isRecycled) return existingTex
        val texId = if (existingTex != 0) existingTex else {
            val arr = IntArray(1)
            GLES30.glGenTextures(1, arr, 0)
            arr[0]
        }
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
        setLinearClamp(texId)
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bmp, 0)
        return texId
    }

    /**
     * Renders [inputTexId] into the currently bound destination FBO (e.g., Media3 output FBO or EGL pbuffer/screen).
     */
    fun render(
        inputTexId: Int,
        width: Int,
        height: Int,
        presentationTimeUs: Long,
        snap: ShaderUniformSnapshot,
        isPreview: Boolean
    ) {
        ensureInitialized()
        ensureFbos(width, height)
        syncAuxiliaryTextures(snap)

        val destFbo = IntArray(1)
        GLES30.glGetIntegerv(GLES30.GL_FRAMEBUFFER_BINDING, destFbo, 0)

        val adj = snap.adjustments
        val vfx = snap.vfx
        val ai = snap.ai
        val timeSec = (presentationTimeUs.coerceAtLeast(0L) / 1_000_000.0).toFloat()

        // PASS 1: Master Adjustments + CAS Sharpen + Denoise + ACES HDR + 3D LUT + AI Mask -> fboA (texA)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fboA)
        GLES30.glViewport(0, 0, width, height)
        GLES30.glUseProgram(gradeProgram)

        bindTex2D(gradeProgram, "uTex", 0, inputTexId)
        val activeLutTex = if (snap.lut.selectedId != "none" && lutTexId != 0) lutTexId else defaultWhiteTexId
        val lutEnabled = (snap.lut.selectedId != "none" && lutTexId != 0 && snap.lutBitmap != null)
        bindTex2D(gradeProgram, "uLutTex", 1, activeLutTex)

        val activeMaskTex = if (maskTexId != 0 && snap.maskBitmap != null) maskTexId else defaultWhiteTexId
        val hasMask = (maskTexId != 0 && snap.maskBitmap != null)
        bindTex2D(gradeProgram, "uMaskTex", 2, activeMaskTex)

        setUniform2f(gradeProgram, "uResolution", width.toFloat(), height.toFloat())
        setUniform1f(gradeProgram, "uIntensity", if (snap.bypassToOriginal && isPreview) 0f else adj.intensity)
        setUniform1f(gradeProgram, "uSharpness", adj.sharpness)
        setUniform1f(gradeProgram, "uDenoise", adj.denoise)
        setUniform1f(gradeProgram, "uContrast", adj.contrast)
        setUniform1f(gradeProgram, "uBrightness", adj.brightness)
        setUniform1f(gradeProgram, "uExposure", adj.exposure)
        setUniform1f(gradeProgram, "uSaturation", adj.saturation)
        setUniform1f(gradeProgram, "uVibrance", adj.vibrance)
        setUniform1f(gradeProgram, "uHighlights", adj.highlights)
        setUniform1f(gradeProgram, "uShadows", adj.shadows)
        setUniform1f(gradeProgram, "uWarmth", adj.warmth)
        setUniform1f(gradeProgram, "uTint", adj.tint)
        setUniform1f(gradeProgram, "uBlackPoint", adj.blackPoint)
        setUniform1f(gradeProgram, "uWhitePoint", adj.whitePoint)
        setUniform1f(gradeProgram, "uHdrToneMap", if (adj.hdrToneMap) 1f else 0f)
        setUniform1f(gradeProgram, "uLutIntensity", if (lutEnabled) snap.lut.intensity else 0f)
        setUniform1f(gradeProgram, "uPortraitBlur", if (hasMask) ai.portraitBlur else 0f)
        setUniform1f(gradeProgram, "uFaceRetouch", if (hasMask) ai.faceRetouch else 0f)
        setUniform1f(gradeProgram, "uEyeClarity", if (hasMask) ai.eyeTeethClarity else 0f)
        drawQuad()

        // PASS 2: Bloom / Halation Bright-Pass + Blur -> fboB (texB)
        if (vfx.bloom > 0.01f && !snap.bypassToOriginal) {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fboB)
            GLES30.glViewport(0, 0, width, height)
            GLES30.glUseProgram(bloomProgram)
            bindTex2D(bloomProgram, "uTex", 0, texA)
            setUniform2f(bloomProgram, "uResolution", width.toFloat(), height.toFloat())
            setUniform1f(bloomProgram, "uBloom", vfx.bloom)
            drawQuad()
        }

        // PASS 3: Composite (Graded + Bloom + Animated VFX + Overlay + Split Compare) -> destFbo
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, destFbo[0])
        GLES30.glViewport(0, 0, width, height)
        GLES30.glUseProgram(compositeProgram)

        bindTex2D(compositeProgram, "uOrigTex", 0, inputTexId)
        bindTex2D(compositeProgram, "uGradedTex", 1, texA)
        bindTex2D(compositeProgram, "uBloomTex", 2, if (vfx.bloom > 0.01f) texB else defaultWhiteTexId)
        val hasOverlay = (snap.overlay.watermarkEnabled && overlayTexId != 0 && snap.overlayBitmap != null)
        bindTex2D(compositeProgram, "uOverlayTex", 3, if (hasOverlay) overlayTexId else defaultWhiteTexId)

        setUniform2f(compositeProgram, "uResolution", width.toFloat(), height.toFloat())
        setUniform1f(compositeProgram, "uTime", timeSec)
        setUniform1f(compositeProgram, "uBloom", if (snap.bypassToOriginal) 0f else vfx.bloom)
        setUniform1f(compositeProgram, "uVignette", if (snap.bypassToOriginal) 0f else vfx.vignette)
        setUniform1f(compositeProgram, "uChromatic", if (snap.bypassToOriginal) 0f else vfx.chromaticAberration)
        setUniform1f(compositeProgram, "uVhs", if (snap.bypassToOriginal) 0f else vfx.vhsRetro)
        setUniform1f(compositeProgram, "uGlitch", if (snap.bypassToOriginal) 0f else vfx.glitch)
        setUniform1f(compositeProgram, "uGrain", if (snap.bypassToOriginal) 0f else vfx.filmGrain)
        setUniform1f(compositeProgram, "uRadialBlur", if (snap.bypassToOriginal) 0f else vfx.radialBlur)

        setUniform1f(compositeProgram, "uHasOverlay", if (hasOverlay && !snap.bypassToOriginal) 1f else 0f)
        setUniform2f(compositeProgram, "uOverlayPos", snap.overlay.posX, snap.overlay.posY)
        setUniform1f(compositeProgram, "uOverlayScale", snap.overlay.scale)
        setUniform1f(compositeProgram, "uOverlayOpacity", snap.overlay.opacity)

        val effectiveMode = when {
            !isPreview -> 2 // Full Enhanced output
            snap.bypassToOriginal -> 1
            snap.compareMode == CompareMode.SPLIT -> 0
            snap.compareMode == CompareMode.ORIGINAL -> 1
            else -> 2
        }
        setUniform1i(compositeProgram, "uCompareMode", effectiveMode)
        setUniform1f(compositeProgram, "uSplitPos", snap.splitPos.coerceIn(0f, 1f))
        drawQuad()
    }

    fun release() {
        deleteFbos()
        deleteTex(lutTexId); lutTexId = 0
        deleteTex(maskTexId); maskTexId = 0
        deleteTex(overlayTexId); overlayTexId = 0
        deleteTex(defaultWhiteTexId); defaultWhiteTexId = 0
        if (gradeProgram != 0) GLES30.glDeleteProgram(gradeProgram); gradeProgram = 0
        if (bloomProgram != 0) GLES30.glDeleteProgram(bloomProgram); bloomProgram = 0
        if (compositeProgram != 0) GLES30.glDeleteProgram(compositeProgram); compositeProgram = 0
    }

    private fun deleteFbos() {
        if (fboA != 0 || fboB != 0) {
            GLES30.glDeleteFramebuffers(2, intArrayOf(fboA, fboB), 0)
            fboA = 0; fboB = 0
        }
        if (texA != 0 || texB != 0) {
            GLES30.glDeleteTextures(2, intArrayOf(texA, texB), 0)
            texA = 0; texB = 0
        }
        allocW = 0; allocH = 0
    }

    private fun deleteTex(id: Int) {
        if (id != 0) GLES30.glDeleteTextures(1, intArrayOf(id), 0)
    }

    private fun drawQuad() {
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

    private fun bindTex2D(program: Int, uniform: String, unit: Int, texId: Int) {
        val loc = GLES30.glGetUniformLocation(program, uniform)
        if (loc < 0) return
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0 + unit)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
        GLES30.glUniform1i(loc, unit)
    }

    private fun setUniform1f(program: Int, name: String, v: Float) {
        val loc = GLES30.glGetUniformLocation(program, name)
        if (loc >= 0) GLES30.glUniform1f(loc, v)
    }

    private fun setUniform2f(program: Int, name: String, x: Float, y: Float) {
        val loc = GLES30.glGetUniformLocation(program, name)
        if (loc >= 0) GLES30.glUniform2f(loc, x, y)
    }

    private fun setUniform1i(program: Int, name: String, v: Int) {
        val loc = GLES30.glGetUniformLocation(program, name)
        if (loc >= 0) GLES30.glUniform1i(loc, v)
    }

    private fun setLinearClamp(texId: Int) {
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
    }

    private fun buildProgram(vs: String, fs: String): Int {
        val v = compileShader(GLES30.GL_VERTEX_SHADER, vs)
        val f = compileShader(GLES30.GL_FRAGMENT_SHADER, fs)
        return GLES30.glCreateProgram().also { p ->
            GLES30.glAttachShader(p, v)
            GLES30.glAttachShader(p, f)
            GLES30.glLinkProgram(p)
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
out vec2 vUv;
void main() {
    gl_Position = vec4(aPos, 0.0, 1.0);
    vUv = aUv;
}
"""

        private const val PASS1_GRADE_LUT_AI_FS = """#version 300 es
precision highp float;
uniform sampler2D uTex;
uniform sampler2D uLutTex;
uniform sampler2D uMaskTex;
uniform vec2 uResolution;
uniform float uIntensity;
uniform float uSharpness;
uniform float uDenoise;
uniform float uContrast;
uniform float uBrightness;
uniform float uExposure;
uniform float uSaturation;
uniform float uVibrance;
uniform float uHighlights;
uniform float uShadows;
uniform float uWarmth;
uniform float uTint;
uniform float uBlackPoint;
uniform float uWhitePoint;
uniform float uHdrToneMap;
uniform float uLutIntensity;
uniform float uPortraitBlur;
uniform float uFaceRetouch;
uniform float uEyeClarity;

in vec2 vUv;
out vec4 fragColor;

vec3 sampleLut64(vec3 col) {
    float blue = clamp(col.b, 0.0, 1.0) * 63.0;
    float z0 = floor(blue);
    float z1 = min(63.0, z0 + 1.0);
    float f = blue - z0;

    vec2 q0 = vec2(mod(z0, 8.0), floor(z0 / 8.0));
    vec2 q1 = vec2(mod(z1, 8.0), floor(z1 / 8.0));

    vec2 offset = vec2(0.5 / 512.0) + clamp(col.rg, 0.0, 1.0) * (63.0 / 512.0);
    vec3 c0 = texture(uLutTex, q0 / 8.0 + offset).rgb;
    vec3 c1 = texture(uLutTex, q1 / 8.0 + offset).rgb;
    return mix(c0, c1, f);
}

vec3 acesFilmic(vec3 x) {
    const float a = 2.51;
    const float b = 0.03;
    const float c = 2.43;
    const float d = 0.59;
    const float e = 0.14;
    return clamp((x * (a * x + b)) / (x * (c * x + d) + e), 0.0, 1.0);
}

void main() {
    vec2 tx = 1.0 / max(uResolution, vec2(1.0));
    vec4 base = texture(uTex, vUv);
    vec3 orig = base.rgb;

    // 1) Edge-preserving spatial denoise (5-tap bilateral)
    vec3 n1 = texture(uTex, vUv + vec2(-tx.x, 0.0)).rgb;
    vec3 n2 = texture(uTex, vUv + vec2(tx.x, 0.0)).rgb;
    vec3 n3 = texture(uTex, vUv + vec2(0.0, -tx.y)).rgb;
    vec3 n4 = texture(uTex, vUv + vec2(0.0, tx.y)).rgb;
    float edge = length(abs(n1 - n2) + abs(n3 - n4));
    float flatMask = exp(-edge * 10.0);
    vec3 avg4 = 0.25 * (n1 + n2 + n3 + n4);
    vec3 work = mix(orig, avg4, clamp(uDenoise * 0.65 * flatMask, 0.0, 0.72));

    // 2) Contrast Adaptive Sharpening (CAS) / Unsharp Kernel
    if (uSharpness > 0.005) {
        vec3 mn = min(min(n1, n2), min(n3, n4));
        vec3 mx = max(max(n1, n2), max(n3, n4));
        vec3 amp = clamp(min(mn, 2.0 - mx) / max(mx, vec3(0.001)), 0.0, 1.0);
        vec3 casWeight = -0.14 * uSharpness * sqrt(amp);
        work = clamp((work + (n1 + n2 + n3 + n4) * casWeight) / (1.0 + 4.0 * casWeight), 0.0, 1.0);
    }

    // 3) AI Mask: Portrait Background Bokeh + Face Skin Smooth / Clarity
    float segMask = texture(uMaskTex, vUv).r; // 1 = subject/face, 0 = background
    if (uPortraitBlur > 0.01) {
        vec2 bStep = tx * (2.5 + uPortraitBlur * 4.5);
        vec3 blurBg = (
            texture(uTex, vUv + vec2(-bStep.x, -bStep.y)).rgb +
            texture(uTex, vUv + vec2( bStep.x, -bStep.y)).rgb +
            texture(uTex, vUv + vec2(-bStep.x,  bStep.y)).rgb +
            texture(uTex, vUv + vec2( bStep.x,  bStep.y)).rgb +
            avg4
        ) * 0.2;
        float bgFactor = (1.0 - smoothstep(0.25, 0.75, segMask)) * uPortraitBlur;
        work = mix(work, blurBg, clamp(bgFactor, 0.0, 0.95));
    }
    if (uFaceRetouch > 0.01) {
        float faceMask = smoothstep(0.45, 0.90, segMask);
        vec3 smoothSkin = mix(work, avg4, clamp(uFaceRetouch * 0.55 * flatMask * faceMask, 0.0, 0.6));
        vec3 clarity = smoothSkin + (smoothSkin - avg4) * (uEyeClarity * 0.65 * (1.0 - flatMask) * faceMask);
        work = clamp(clarity, 0.0, 1.0);
    }

    // 4) Exposure, Black/White point, Shadows/Highlights, Brightness, Contrast
    work *= pow(2.0, uExposure);
    work = (work - uBlackPoint) / max(0.2, uWhitePoint - uBlackPoint);
    work = clamp(work + uBrightness, 0.0, 2.0);

    float luma = dot(work, vec3(0.2126, 0.7152, 0.0722));
    float shadowWeight = pow(clamp(1.0 - luma, 0.0, 1.0), 1.6);
    float highWeight = pow(clamp(luma, 0.0, 1.0), 1.6);
    work += work * (uShadows * shadowWeight * 0.65);
    work += work * (uHighlights * highWeight * 0.45);
    work = (work - 0.5) * uContrast + 0.5;

    if (uHdrToneMap > 0.5) {
        vec3 aces = acesFilmic(max(work, vec3(0.0)) * 1.12);
        work = mix(work, aces, 0.35);
    }

    // 5) Color temperature (Warmth/Tint), Vibrance, Saturation
    work.r += uWarmth * 0.08;
    work.b -= uWarmth * 0.08;
    work.g += uTint * 0.06;

    luma = dot(work, vec3(0.2126, 0.7152, 0.0722));
    float mxC = max(work.r, max(work.g, work.b));
    float mnC = min(work.r, min(work.g, work.b));
    float curSat = mxC - mnC;
    float vibScale = 1.0 + uVibrance * (1.0 - clamp(curSat * 1.6, 0.0, 1.0));
    work = mix(vec3(luma), work, clamp(uSaturation * vibScale, 0.0, 2.2));
    work = clamp(work, 0.0, 1.0);

    // 6) 3D LUT Color Grading
    if (uLutIntensity > 0.005) {
        vec3 graded = sampleLut64(work);
        work = mix(work, graded, clamp(uLutIntensity, 0.0, 1.0));
    }

    vec3 outCol = mix(orig, clamp(work, 0.0, 1.0), clamp(uIntensity, 0.0, 1.0));
    fragColor = vec4(outCol, base.a);
}
"""

        private const val PASS2_BLOOM_BLUR_FS = """#version 300 es
precision mediump float;
uniform sampler2D uTex;
uniform vec2 uResolution;
uniform float uBloom;
in vec2 vUv;
out vec4 fragColor;

void main() {
    vec2 tx = (2.2 + uBloom * 2.5) / max(uResolution, vec2(1.0));
    vec3 sum = vec3(0.0);
    vec2 offs[9] = vec2[](
        vec2(-1.0, -1.0), vec2(0.0, -1.0), vec2(1.0, -1.0),
        vec2(-1.0,  0.0), vec2(0.0,  0.0), vec2(1.0,  0.0),
        vec2(-1.0,  1.0), vec2(0.0,  1.0), vec2(1.0,  1.0)
    );
    for (int i = 0; i < 9; i++) {
        vec3 c = texture(uTex, vUv + offs[i] * tx).rgb;
        float lum = dot(c, vec3(0.2126, 0.7152, 0.0722));
        vec3 bright = max(c - vec3(0.58), vec3(0.0)) * smoothstep(0.45, 0.95, lum);
        sum += bright;
    }
    fragColor = vec4((sum / 9.0) * (1.4 * uBloom), 1.0);
}
"""

        private const val PASS3_COMPOSITE_VFX_FS = """#version 300 es
precision highp float;
uniform sampler2D uOrigTex;
uniform sampler2D uGradedTex;
uniform sampler2D uBloomTex;
uniform sampler2D uOverlayTex;
uniform vec2 uResolution;
uniform float uTime;
uniform float uBloom;
uniform float uVignette;
uniform float uChromatic;
uniform float uVhs;
uniform float uGlitch;
uniform float uGrain;
uniform float uRadialBlur;
uniform float uHasOverlay;
uniform vec2 uOverlayPos;
uniform float uOverlayScale;
uniform float uOverlayOpacity;
uniform int uCompareMode;
uniform float uSplitPos;

in vec2 vUv;
out vec4 fragColor;

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

void main() {
    if (uCompareMode == 1 || (uCompareMode == 0 && vUv.x < uSplitPos)) {
        fragColor = texture(uOrigTex, vUv);
        return;
    }

    vec2 uv = vUv;

    // 1) Glitch block pulse
    if (uGlitch > 0.005) {
        float band = floor(uv.y * 28.0);
        float tick = floor(uTime * 12.0);
        float rnd = hash12(vec2(band, tick));
        if (rnd > 1.0 - (0.28 * uGlitch)) {
            uv.x += (hash12(vec2(tick, band)) - 0.5) * 0.08 * uGlitch;
        }
    }

    // 2) VHS tracking wobble & scanline jitter
    if (uVhs > 0.005) {
        float wob = sin(uv.y * 120.0 + uTime * 22.0) * 0.0025 * uVhs;
        uv.x += wob;
    }

    // 3) Radial Zoom Blur + Chromatic Aberration
    vec2 dir = uv - vec2(0.5);
    vec3 col = texture(uGradedTex, clamp(uv, 0.001, 0.999)).rgb;

    if (uRadialBlur > 0.005) {
        vec3 acc = col;
        for (int i = 1; i <= 5; i++) {
            float sc = 1.0 - float(i) * 0.015 * uRadialBlur;
            acc += texture(uGradedTex, clamp(vec2(0.5) + dir * sc, 0.001, 0.999)).rgb;
        }
        col = acc / 6.0;
    }

    if (uChromatic > 0.005 || uGlitch > 0.005) {
        float shift = (uChromatic * 0.018 + uGlitch * 0.012) * length(dir);
        float rC = texture(uGradedTex, clamp(uv + dir * shift, 0.001, 0.999)).r;
        float bC = texture(uGradedTex, clamp(uv - dir * shift, 0.001, 0.999)).b;
        col = vec3(rC, col.g, bC);
    }

    // 4) Additive Bloom / Halation
    if (uBloom > 0.01) {
        col += texture(uBloomTex, uv).rgb;
    }

    // 5) VHS scanlines
    if (uVhs > 0.005) {
        float scan = 0.90 + 0.10 * sin(vUv.y * uResolution.y * 1.5);
        col *= mix(1.0, scan, uVhs * 0.75);
    }

    // 6) Procedural Film Grain
    if (uGrain > 0.005) {
        float n = hash12(vUv * uResolution + vec2(fract(uTime * 17.3) * 100.0)) - 0.5;
        col += vec3(n * uGrain * 0.18);
    }

    // 7) Vignette
    if (uVignette > 0.005) {
        float d = length(vUv - vec2(0.5));
        float vig = smoothstep(0.85, 0.25, d * (0.85 + uVignette * 0.75));
        col *= mix(1.0, vig, uVignette * 0.92);
    }

    // 8) Animated / PNG Overlay or Watermark
    if (uHasOverlay > 0.5) {
        vec2 boxSize = vec2(0.22 * uOverlayScale, 0.08 * uOverlayScale * (uResolution.x / max(uResolution.y, 1.0)));
        vec2 oUv = (vUv - (uOverlayPos - boxSize * 0.5)) / max(boxSize, vec2(0.001));
        if (oUv.x >= 0.0 && oUv.x <= 1.0 && oUv.y >= 0.0 && oUv.y <= 1.0) {
            vec4 ov = texture(uOverlayTex, vec2(oUv.x, 1.0 - oUv.y));
            col = mix(col, ov.rgb, ov.a * uOverlayOpacity);
        }
    }

    fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}
"""
    }
}
