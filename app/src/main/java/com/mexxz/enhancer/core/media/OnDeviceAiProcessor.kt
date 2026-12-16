package com.mexxz.enhancer.core.media

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.nio.ByteOrder
import kotlin.coroutines.resume
import kotlin.math.roundToInt

/**
 * On-device ML Kit Selfie Segmentation + Face Detection mask generator
 * and overlay/watermark texture renderer.
 */
object OnDeviceAiProcessor {

    private val segmenter by lazy {
        val opts = SelfieSegmenterOptions.Builder()
            .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
            .build()
        Segmentation.getClient(opts)
    }

    private val faceDetector by lazy {
        val opts = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_NONE)
            .build()
        FaceDetection.getClient(opts)
    }

    suspend fun generatePortraitAndFaceMask(source: Bitmap): Bitmap? {
        val segMask = runSegmentationMask(source)
        val faceBoxes = detectFaceBoxes(source)
        if (segMask == null && faceBoxes.isEmpty()) return null

        val w = segMask?.width ?: 256
        val h = segMask?.height ?: ((source.height.toFloat() / source.width.coerceAtLeast(1)) * 256).roundToInt().coerceIn(64, 512)
        val out = segMask?.copy(Bitmap.Config.ARGB_8888, true)
            ?: Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)

        if (faceBoxes.isNotEmpty()) {
            val canvas = Canvas(out)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(255, 255, 255, 255)
                style = Paint.Style.FILL
            }
            val sx = w.toFloat() / source.width.coerceAtLeast(1).toFloat()
            val sy = h.toFloat() / source.height.coerceAtLeast(1).toFloat()
            faceBoxes.forEach { r ->
                canvas.drawOval(RectF(r.left * sx, r.top * sy, r.right * sx, r.bottom * sy), paint)
            }
        }
        return out
    }

    private suspend fun runSegmentationMask(bitmap: Bitmap): Bitmap? =
        suspendCancellableCoroutine { cont ->
            val input = InputImage.fromBitmap(bitmap, 0)
            segmenter.process(input)
                .addOnSuccessListener { mask ->
                    runCatching {
                        val mw = mask.width
                        val mh = mask.height
                        val buf = mask.buffer.duplicate().order(ByteOrder.nativeOrder()).asFloatBuffer()
                        val pixels = IntArray(mw * mh)
                        for (i in pixels.indices) {
                            val conf = if (buf.hasRemaining()) buf.get().coerceIn(0f, 1f) else 0f
                            val v = (conf * 255f).roundToInt().coerceIn(0, 255)
                            pixels[i] = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
                        }
                        Bitmap.createBitmap(pixels, mw, mh, Bitmap.Config.ARGB_8888)
                    }.onSuccess {
                        if (cont.isActive) cont.resume(it)
                    }.onFailure {
                        if (cont.isActive) cont.resume(null)
                    }
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume(null)
                }
        }

    private suspend fun detectFaceBoxes(bitmap: Bitmap): List<android.graphics.Rect> =
        suspendCancellableCoroutine { cont ->
            val input = InputImage.fromBitmap(bitmap, 0)
            faceDetector.process(input)
                .addOnSuccessListener { faces ->
                    if (cont.isActive) cont.resume(faces.map { it.boundingBox })
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume(emptyList())
                }
        }

    fun renderWatermarkBitmap(label: String): Bitmap {
        val text = label.trim().ifEmpty { "MEXXZ" }.take(18)
        val w = 360
        val h = 96
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(175, 14, 14, 18)
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(RectF(4f, 4f, w - 4f, h - 4f), 26f, 26f, bgPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), Color.CYAN, Color.rgb(167, 139, 250), Shader.TileMode.CLAMP)
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawRoundRect(RectF(5f, 5f, w - 5f, h - 5f), 25f, 25f, borderPaint)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 38f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val yPos = h / 2f - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(text, w / 2f, yPos, textPaint)
        return bmp
    }
}
