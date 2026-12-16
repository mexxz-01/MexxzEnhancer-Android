package com.mexxz.enhancer.core.gl

import android.graphics.Bitmap
import kotlin.math.roundToInt

data class ParsedCubeLut(
    val title: String,
    val size: Int,
    val pixelsArgb: IntArray,
    val textureWidth: Int,
    val textureHeight: Int
) {
    fun toBitmap(): Bitmap {
        return Bitmap.createBitmap(pixelsArgb, textureWidth, textureHeight, Bitmap.Config.ARGB_8888)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ParsedCubeLut) return false
        return title == other.title && size == other.size &&
            textureWidth == other.textureWidth && textureHeight == other.textureHeight &&
            pixelsArgb.contentEquals(other.pixelsArgb)
    }

    override fun hashCode(): Int = title.hashCode() * 31 + size
}

/**
 * Pure Kotlin parser for Adobe/Resolve .cube 3D LUT files -> 512x512 (or tiled) 2D texture.
 * Standard tile packing matches our GLSL 3D LUT sampler: 8x8 tiles for N=64 (512x512),
 * resampled trilinearly if input .cube size != 64 (e.g., 17 or 33).
 */
object LutCubeParser {
    private const val TARGET_SIZE = 64
    private const val TEX_DIM = 512

    fun parse(cubeText: String): ParsedCubeLut {
        var title = "Custom LUT"
        var size = 0
        val triplets = ArrayList<Float>(33 * 33 * 33 * 3)

        cubeText.lineSequence().forEach { rawLine ->
            val line = rawLine.substringBefore('#').trim()
            if (line.isEmpty()) return@forEach
            when {
                line.startsWith("TITLE", ignoreCase = true) -> {
                    title = line.substringAfter(' ').trim().trim('"').ifEmpty { title }
                }
                line.startsWith("LUT_3D_SIZE", ignoreCase = true) -> {
                    size = line.substringAfter(' ').trim().toIntOrNull()
                        ?: throw IllegalArgumentException("Invalid LUT_3D_SIZE: $line")
                }
                line.startsWith("DOMAIN_", ignoreCase = true) ||
                    line.startsWith("LUT_1D_", ignoreCase = true) -> {
                    // Metadata ignored (standard 0..1 domain assumed)
                }
                else -> {
                    val parts = line.split(Regex("\\s+"))
                    if (parts.size >= 3) {
                        val r = parts[0].toFloatOrNull()
                        val g = parts[1].toFloatOrNull()
                        val b = parts[2].toFloatOrNull()
                        if (r != null && g != null && b != null) {
                            triplets.add(r.coerceIn(0f, 1f))
                            triplets.add(g.coerceIn(0f, 1f))
                            triplets.add(b.coerceIn(0f, 1f))
                        }
                    }
                }
            }
        }

        require(size in 2..128) { "Missing or invalid LUT_3D_SIZE ($size)" }
        val expected = size * size * size * 3
        require(triplets.size >= expected) {
            "Expected $expected floats for ${size}^3 LUT, found ${triplets.size}"
        }

        val pixels = IntArray(TEX_DIM * TEX_DIM)
        for (bz in 0 until TARGET_SIZE) {
            val tileX = (bz % 8) * TARGET_SIZE
            val tileY = (bz / 8) * TARGET_SIZE
            val fb = bz.toFloat() / (TARGET_SIZE - 1).toFloat()
            for (gy in 0 until TARGET_SIZE) {
                val fg = gy.toFloat() / (TARGET_SIZE - 1).toFloat()
                for (rx in 0 until TARGET_SIZE) {
                    val fr = rx.toFloat() / (TARGET_SIZE - 1).toFloat()
                    val (sr, sg, sb) = if (size == TARGET_SIZE) {
                        val idx = ((bz * size + gy) * size + rx) * 3
                        Triple(triplets[idx], triplets[idx + 1], triplets[idx + 2])
                    } else {
                        sampleTrilinear(triplets, size, fr, fg, fb)
                    }
                    val ri = (sr.coerceIn(0f, 1f) * 255f).roundToInt()
                    val gi = (sg.coerceIn(0f, 1f) * 255f).roundToInt()
                    val bi = (sb.coerceIn(0f, 1f) * 255f).roundToInt()
                    pixels[(tileY + gy) * TEX_DIM + (tileX + rx)] =
                        (0xFF shl 24) or (ri shl 16) or (gi shl 8) or bi
                }
            }
        }

        return ParsedCubeLut(
            title = title,
            size = size,
            pixelsArgb = pixels,
            textureWidth = TEX_DIM,
            textureHeight = TEX_DIM
        )
    }

    private fun sampleTrilinear(
        data: List<Float>,
        n: Int,
        r: Float,
        g: Float,
        b: Float
    ): Triple<Float, Float, Float> {
        val fx = r * (n - 1)
        val fy = g * (n - 1)
        val fz = b * (n - 1)
        val x0 = fx.toInt().coerceIn(0, n - 1)
        val y0 = fy.toInt().coerceIn(0, n - 1)
        val z0 = fz.toInt().coerceIn(0, n - 1)
        val x1 = (x0 + 1).coerceAtMost(n - 1)
        val y1 = (y0 + 1).coerceAtMost(n - 1)
        val z1 = (z0 + 1).coerceAtMost(n - 1)
        val tx = fx - x0
        val ty = fy - y0
        val tz = fz - z0

        fun fetch(x: Int, y: Int, z: Int, ch: Int): Float =
            data[((z * n + y) * n + x) * 3 + ch]

        fun interpCh(ch: Int): Float {
            val c00 = fetch(x0, y0, z0, ch) * (1f - tx) + fetch(x1, y0, z0, ch) * tx
            val c10 = fetch(x0, y1, z0, ch) * (1f - tx) + fetch(x1, y1, z0, ch) * tx
            val c01 = fetch(x0, y0, z1, ch) * (1f - tx) + fetch(x1, y0, z1, ch) * tx
            val c11 = fetch(x0, y1, z1, ch) * (1f - tx) + fetch(x1, y1, z1, ch) * tx
            val c0 = c00 * (1f - ty) + c10 * ty
            val c1 = c01 * (1f - ty) + c11 * ty
            return c0 * (1f - tz) + c1 * tz
        }

        return Triple(interpCh(0), interpCh(1), interpCh(2))
    }
}
