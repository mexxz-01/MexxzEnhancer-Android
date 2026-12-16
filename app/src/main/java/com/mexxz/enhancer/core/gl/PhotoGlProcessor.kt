package com.mexxz.enhancer.core.gl

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import com.mexxz.enhancer.core.model.PhotoExportFormat
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.microedition.khronos.opengles.GL10

/**
 * Offscreen EGLSurface + GLSurfaceView.Renderer photo pipeline sharing
 * the exact same ShaderChainManager GLSL passes as Media3 video preview & export.
 */
object PhotoGlProcessor {

    fun decodeOrientedBitmap(context: Context, uri: Uri, maxLongSide: Int = 4096): Bitmap? {
        val orientation = context.contentResolver.openInputStream(uri)?.use { inp ->
            runCatching {
                ExifInterface(inp).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }

        var sample = 1
        val longSide = maxOf(bounds.outWidth, bounds.outHeight)
        while (longSide / sample > maxLongSide) {
            sample *= 2
        }

        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val raw = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return null

        val m = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.preScale(1f, -1f)
            else -> return raw
        }
        return Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true).also {
            if (it !== raw) raw.recycle()
        }
    }

    /**
     * Renders [srcBitmap] through [ShaderChainManager] using an offscreen EGL14 GLES 3.0 Pbuffer.
     */
    fun renderOffscreen(srcBitmap: Bitmap, snap: ShaderUniformSnapshot): Bitmap {
        val w = srcBitmap.width.coerceAtLeast(2)
        val h = srcBitmap.height.coerceAtLeast(2)

        val display: EGLDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        val vers = IntArray(2)
        EGL14.eglInitialize(display, vers, 0, vers, 1)

        val cfgAttrs = intArrayOf(
            EGL14.EGL_RENDERABLE_TYPE, 0x0040, // EGL_OPENGL_ES3_BIT_KHR
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_NONE
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val numCfg = IntArray(1)
        EGL14.eglChooseConfig(display, cfgAttrs, 0, configs, 0, 1, numCfg, 0)
        val cfg = configs[0] ?: error("No EGL ES3 config available")

        val ctxAttrs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE)
        val eglCtx: EGLContext = EGL14.eglCreateContext(display, cfg, EGL14.EGL_NO_CONTEXT, ctxAttrs, 0)

        val surfAttrs = intArrayOf(EGL14.EGL_WIDTH, w, EGL14.EGL_HEIGHT, h, EGL14.EGL_NONE)
        val eglSurf: EGLSurface = EGL14.eglCreatePbufferSurface(display, cfg, surfAttrs, 0)
        EGL14.eglMakeCurrent(display, eglSurf, eglSurf, eglCtx)

        val chain = ShaderChainManager()
        val tex = IntArray(1)
        val readBuf = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.nativeOrder())

        try {
            chain.ensureInitialized()
            GLES30.glGenTextures(1, tex, 0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex[0])
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
            GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, srcBitmap, 0)

            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
            chain.render(
                inputTexId = tex[0],
                width = w,
                height = h,
                presentationTimeUs = 0L,
                snap = snap,
                isPreview = false
            )
            GLES30.glFinish()
            readBuf.position(0)
            GLES30.glReadPixels(0, 0, w, h, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, readBuf)
        } finally {
            chain.release()
            if (tex[0] != 0) GLES30.glDeleteTextures(1, tex, 0)
            EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            EGL14.eglDestroySurface(display, eglSurf)
            EGL14.eglDestroyContext(display, eglCtx)
            EGL14.eglTerminate(display)
        }

        val outBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        readBuf.position(0)
        outBmp.copyPixelsFromBuffer(readBuf)
        return outBmp
    }

    fun exportPhotoToGallery(
        context: Context,
        rendered: Bitmap,
        origName: String,
        format: PhotoExportFormat,
        quality: Int
    ): Uri? {
        val base = origName.substringBeforeLast('.')
        val outName = "${base}_mexxz_${System.currentTimeMillis()}.${format.ext}"
        val tmp = File(context.cacheDir, outName)

        val compressFmt = when (format) {
            PhotoExportFormat.JPEG -> Bitmap.CompressFormat.JPEG
            PhotoExportFormat.PNG -> Bitmap.CompressFormat.PNG
            PhotoExportFormat.WEBP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                @Suppress("DEPRECATION")
                Bitmap.CompressFormat.WEBP
            }
        }
        FileOutputStream(tmp).use { fos ->
            rendered.compress(compressFmt, quality.coerceIn(50, 100), fos)
        }

        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, outName)
            put(MediaStore.Images.Media.MIME_TYPE, format.mime)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/MexxzEnhancer")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        resolver.openOutputStream(uri)?.use { out ->
            tmp.inputStream().use { it.copyTo(out, 32 * 1024) }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
        tmp.delete()
        return uri
    }
}

/**
 * Live GLSurfaceView.Renderer for photo editing using the exact same ShaderChainManager.
 */
class PhotoPreviewRenderer(
    private val snapshotProvider: () -> ShaderUniformSnapshot
) : GLSurfaceView.Renderer {

    @Volatile var photoBitmap: Bitmap? = null
    @Volatile var photoVersion: Long = 0L

    private val chain = ShaderChainManager()
    private var srcTexId = 0
    private var uploadedVersion = -1L
    private var viewW = 1
    private var viewH = 1

    override fun onSurfaceCreated(gl: GL10?, config: javax.microedition.khronos.egl.EGLConfig?) {
        chain.ensureInitialized()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewW = width.coerceAtLeast(1)
        viewH = height.coerceAtLeast(1)
        GLES30.glViewport(0, 0, viewW, viewH)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES30.glClearColor(0.055f, 0.055f, 0.07f, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)

        val bmp = photoBitmap ?: return
        if (bmp.isRecycled) return

        if (photoVersion != uploadedVersion || srcTexId == 0) {
            uploadedVersion = photoVersion
            if (srcTexId == 0) {
                val arr = IntArray(1)
                GLES30.glGenTextures(1, arr, 0)
                srcTexId = arr[0]
            }
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, srcTexId)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
            val flipM = Matrix().apply { postScale(1f, -1f) }
            val flipped = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, flipM, false)
            GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, flipped, 0)
            if (flipped !== bmp) flipped.recycle()
        }

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        chain.render(
            inputTexId = srcTexId,
            width = viewW,
            height = viewH,
            presentationTimeUs = System.nanoTime() / 1000L,
            snap = snapshotProvider(),
            isPreview = true
        )
    }

    fun release() {
        chain.release()
        if (srcTexId != 0) {
            GLES30.glDeleteTextures(1, intArrayOf(srcTexId), 0)
            srcTexId = 0
        }
    }
}
