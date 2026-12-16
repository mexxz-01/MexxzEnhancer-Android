package com.mexxz.enhancer

import com.mexxz.enhancer.ai.AiStudioClient
import com.mexxz.enhancer.app.AppUpdater
import com.mexxz.enhancer.app.FormatPresets
import com.mexxz.enhancer.model.EnhancementSliders
import com.mexxz.enhancer.model.OutputFormatPreset
import com.mexxz.enhancer.model.ScaleAspectMode
import com.mexxz.enhancer.model.UpscaleTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FormatPresetsTest {

    @Test
    fun targetDimensions_preserveAspectAndEvenBounds() {
        val (w2, h2) = FormatPresets.computeTargetDimensions(1280, 720, UpscaleTarget.X2)
        assertEquals(2560, w2)
        assertEquals(1440, h2)

        val (w1080, h1080) = FormatPresets.computeTargetDimensions(1280, 720, UpscaleTarget.P1080)
        assertEquals(1920, w1080)
        assertEquals(1080, h1080)

        val (w4k, h4k) = FormatPresets.computeTargetDimensions(1920, 1080, UpscaleTarget.P2160)
        assertEquals(3840, w4k)
        assertEquals(2160, h4k)

        // Portrait 9:16 stays 9:16 (never 1080x1080)
        val (pw, ph) = FormatPresets.computeTargetDimensions(1080, 1920, UpscaleTarget.P2160)
        assertEquals(2160, pw)
        assertEquals(3840, ph)

        // Square 1080x1080 cropped cleanly to 16:9 1080p / 4K
        val (crop16w, crop16h) = FormatPresets.computeTargetDimensions(1080, 1080, UpscaleTarget.P1080, ScaleAspectMode.RATIO_16_9)
        assertEquals(1920, crop16w)
        assertEquals(1080, crop16h)

        val (crop4kw, crop4kh) = FormatPresets.computeTargetDimensions(1080, 1080, UpscaleTarget.P2160, ScaleAspectMode.RATIO_16_9)
        assertEquals(3840, crop4kw)
        assertEquals(2160, crop4kh)
    }

    @Test
    fun targetDimensions_clampLongSideAndKeepEven() {
        val (w, h) = FormatPresets.computeTargetDimensions(1921, 1081, UpscaleTarget.X4, maxLongSide = 4096)
        assertTrue(w <= 4096)
        assertEquals(0, w % 2)
        assertEquals(0, h % 2)
    }

    @Test
    fun bitrateAutoScalesWithResolution() {
        val hd = FormatPresets.computeBitrateBps(1280, 720, 30f, null, OutputFormatPreset.H265_MAIN_HW)
        val uhd = FormatPresets.computeBitrateBps(3840, 2160, 60f, null, OutputFormatPreset.H265_MAIN_HW)
        assertTrue(uhd > hd * 4)
        assertEquals(25_000_000, FormatPresets.computeBitrateBps(1920, 1080, 30f, 25f, OutputFormatPreset.H264_HIGH_HW))
    }

    @Test
    fun sliderNormalizationMatchesAutoPreset() {
        val arr = EnhancementSliders.AUTO_PRESET.toNormalizedFloatArray()
        assertEquals(7, arr.size)
        assertEquals(0.50f, arr[0], 1e-4f)
        assertEquals(0.30f, arr[3], 1e-4f)
        assertEquals(0.00f, arr[6], 1e-4f)
    }

    @Test
    fun aiStudioJsonParserExtractsSlidersAndGrade() {
        val fakeResponse = """
            {
              "candidates": [{
                "content": {
                  "parts": [{
                    "text": "{\"critique\":\"Slight compression blocking and soft motion edges.\",\"presetName\":\"Cinema Crisp\",\"recoverDetails\":68,\"revertCompression\":64,\"sharpen\":52,\"reduceNoise\":35,\"deblur\":40,\"dehalo\":10,\"recoverOriginal\":5,\"contrast\":1.08,\"saturation\":1.12,\"recommendHdr\":true}"
                  }]
                }
              }]
            }
        """.trimIndent()
        val res = AiStudioClient.parseMasteringResponse(fakeResponse)
        assertTrue(res.ok)
        assertEquals("Cinema Crisp", res.presetName)
        assertEquals(68, res.sliders.recoverDetails)
        assertEquals(64, res.sliders.revertCompression)
        assertEquals(1.08f, res.contrast, 1e-4f)
        assertEquals(1.12f, res.saturation, 1e-4f)
        assertTrue(res.recommendHdr)
    }

    @Test
    fun appUpdaterSemverComparesAccurately() {
        assertTrue(AppUpdater.compareSemver("3.4.0", "3.3.0") > 0)
        assertTrue(AppUpdater.compareSemver("3.3.1", "3.3.0") > 0)
        assertEquals(0, AppUpdater.compareSemver("3.3.0", "3.3.0"))
        assertTrue(AppUpdater.compareSemver("3.2.9", "3.3.0") < 0)
    }
}
