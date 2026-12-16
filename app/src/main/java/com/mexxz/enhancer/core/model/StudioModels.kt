package com.mexxz.enhancer.core.model

import android.net.Uri
import androidx.compose.runtime.Immutable
import com.mexxz.enhancer.model.ScaleAspectMode

enum class StudioMediaKind { VIDEO, PHOTO }

@Immutable
data class AdjustmentParams(
    val intensity: Float = 0.85f,       // master blend 0..1
    val sharpness: Float = 0.35f,       // CAS sharpen 0..1
    val denoise: Float = 0.20f,         // bilateral denoise 0..1
    val contrast: Float = 1.04f,        // 0.6..1.6
    val brightness: Float = 0.0f,       // -0.3..0.3
    val exposure: Float = 0.0f,         // -1.0..1.0 EV
    val saturation: Float = 1.06f,      // 0.0..2.0
    val vibrance: Float = 0.20f,        // -0.5..1.0
    val highlights: Float = 0.0f,       // -1.0..1.0
    val shadows: Float = 0.12f,         // -1.0..1.0
    val warmth: Float = 0.0f,           // -1.0..1.0
    val tint: Float = 0.0f,             // -1.0..1.0
    val blackPoint: Float = 0.0f,       // -0.2..0.2
    val whitePoint: Float = 1.0f,       // 0.8..1.2
    val hdrToneMap: Boolean = true
) {
    companion object {
        val DEFAULT = AdjustmentParams()
        val AUTO_ENHANCE = AdjustmentParams(
            intensity = 1.0f,
            sharpness = 0.55f,
            denoise = 0.28f,
            contrast = 1.10f,
            brightness = 0.02f,
            exposure = 0.06f,
            saturation = 1.10f,
            vibrance = 0.32f,
            highlights = -0.14f,
            shadows = 0.24f,
            warmth = 0.04f,
            tint = 0.0f,
            blackPoint = 0.015f,
            whitePoint = 1.02f,
            hdrToneMap = true
        )
    }
}

@Immutable
data class LutFilterParams(
    val selectedId: String = "none",
    val selectedName: String = "Original",
    val intensity: Float = 0.85f
)

@Immutable
data class VfxParams(
    val bloom: Float = 0.0f,
    val vignette: Float = 0.0f,
    val chromaticAberration: Float = 0.0f,
    val vhsRetro: Float = 0.0f,
    val glitch: Float = 0.0f,
    val filmGrain: Float = 0.0f,
    val radialBlur: Float = 0.0f
)

@Immutable
data class AiSmartParams(
    val superRes2x: Boolean = false,
    val portraitBlur: Float = 0.0f,
    val faceRetouch: Float = 0.0f,
    val eyeTeethClarity: Float = 0.0f,
    val geminiAiActive: Boolean = false,
    val geminiCritique: String = "",
    val geminiPresetName: String = ""
)

@Immutable
data class AudioParams(
    val volumeGain: Float = 1.0f,     // 0.0..2.0
    val fadeInSec: Float = 0.0f,      // 0.0..5.0
    val fadeOutSec: Float = 0.0f,     // 0.0..5.0
    val voiceClarity: Float = 0.0f,   // 0.0..1.0 EQ + compressor
    val muted: Boolean = false
)

@Immutable
data class OverlayParams(
    val watermarkEnabled: Boolean = false,
    val watermarkText: String = "MEXXZ",
    val posX: Float = 0.84f,          // 0..1 normalized
    val posY: Float = 0.88f,          // 0..1 normalized
    val scale: Float = 1.0f,          // 0.4..2.0
    val opacity: Float = 0.85f        // 0..1
)

@Immutable
data class StudioEditState(
    val adjustments: AdjustmentParams = AdjustmentParams.DEFAULT,
    val lut: LutFilterParams = LutFilterParams(),
    val vfx: VfxParams = VfxParams(),
    val ai: AiSmartParams = AiSmartParams(),
    val audio: AudioParams = AudioParams(),
    val overlay: OverlayParams = OverlayParams(),
    val aspectMode: ScaleAspectMode = ScaleAspectMode.SOURCE,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 0L
)

enum class ExportResPreset(val label: String, val shortSidePx: Int, val isPro: Boolean) {
    P720("720p", 720, false),
    P1080("1080p", 1080, false),
    QHD_2K("2K", 1440, true),
    UHD_4K("4K", 2160, true)
}

enum class ExportFpsPreset(val label: String, val fps: Int) {
    FPS_24("24 fps", 24),
    FPS_30("30 fps", 30),
    FPS_60("60 fps", 60)
}

enum class BitrateTier(val label: String, val bpp: Double) {
    STANDARD("Standard", 0.08),
    HIGH("High", 0.13),
    ULTRA("Ultra", 0.22)
}

enum class CodecChoice(val label: String, val mime: String, val isPro: Boolean) {
    H264("H.264", "video/avc", false),
    HEVC("H.265 HEVC", "video/hevc", true)
}

enum class PhotoExportFormat(val label: String, val ext: String, val mime: String) {
    JPEG("JPEG", "jpg", "image/jpeg"),
    PNG("PNG", "png", "image/png"),
    WEBP("WebP", "webp", "image/webp")
}

@Immutable
data class StudioExportConfig(
    val resPreset: ExportResPreset = ExportResPreset.P1080,
    val fpsPreset: ExportFpsPreset = ExportFpsPreset.FPS_30,
    val bitrateTier: BitrateTier = BitrateTier.HIGH,
    val codec: CodecChoice = CodecChoice.HEVC,
    val photoFormat: PhotoExportFormat = PhotoExportFormat.JPEG,
    val photoQuality: Int = 95
)

@Immutable
data class ActiveMediaItem(
    val id: String,
    val uri: Uri,
    val name: String,
    val kind: StudioMediaKind,
    val width: Int,
    val height: Int,
    val rotation: Int = 0,
    val fps: Float = 30f,
    val durationMs: Long = 0L,
    val mimeType: String = "video/mp4",
    val thumbPath: String? = null
)

@Immutable
data class StudioExportProgress(
    val running: Boolean = false,
    val progress: Float = 0f,
    val phase: String = "Idle",
    val outputUri: Uri? = null,
    val outputPath: String? = null,
    val error: String? = null
)
