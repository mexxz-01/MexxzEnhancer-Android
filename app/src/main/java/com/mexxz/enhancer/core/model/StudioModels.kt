package com.mexxz.enhancer.core.model

import android.net.Uri
import androidx.compose.runtime.Immutable
import com.mexxz.enhancer.model.ScaleAspectMode
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.math.min

enum class StudioMediaKind { VIDEO, PHOTO }

@Immutable
@Serializable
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
@Serializable
data class LutFilterParams(
    val selectedId: String = "none",
    val selectedName: String = "Original",
    val intensity: Float = 0.85f
)

@Immutable
@Serializable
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
@Serializable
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
@Serializable
data class AudioParams(
    val volumeGain: Float = 1.0f,     // 0.0..2.0
    val fadeInSec: Float = 0.0f,      // 0.0..5.0
    val fadeOutSec: Float = 0.0f,     // 0.0..5.0
    val voiceClarity: Float = 0.0f,   // 0.0..1.0 EQ + compressor
    val muted: Boolean = false
)

@Immutable
@Serializable
data class OverlayParams(
    val watermarkEnabled: Boolean = false,
    val watermarkText: String = "MEXXZ",
    val posX: Float = 0.84f,          // 0..1 normalized
    val posY: Float = 0.88f,          // 0..1 normalized
    val scale: Float = 1.0f,          // 0.4..2.0
    val opacity: Float = 0.85f        // 0..1
)

@Immutable
@Serializable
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

@Immutable
data class StudioTemplatePreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val tag: String,
    val accentHex: Long,
    val state: StudioEditState
)

object StudioTemplates {
    val PRESETS: List<StudioTemplatePreset> = listOf(
        StudioTemplatePreset(
            id = "tpl_cinematic_4k",
            title = "Cinematic 4K",
            subtitle = "Teal & Orange + ACES + Halation",
            tag = "FILM",
            accentHex = 0xFF00E5FFL,
            state = StudioEditState(
                adjustments = AdjustmentParams.AUTO_ENHANCE.copy(contrast = 1.12f, shadows = 0.18f, highlights = -0.22f),
                lut = LutFilterParams("cinematic_teal_orange", "Cinematic Teal & Orange", 0.78f),
                vfx = VfxParams(bloom = 0.22f, vignette = 0.28f, filmGrain = 0.10f)
            )
        ),
        StudioTemplatePreset(
            id = "tpl_anime_clean",
            title = "Anime Clean",
            subtitle = "Crisp CAS + Vivid Pop + Denoise",
            tag = "ANIME",
            accentHex = 0xFFA78BFAL,
            state = StudioEditState(
                adjustments = AdjustmentParams(
                    intensity = 1.0f, sharpness = 0.72f, denoise = 0.42f, contrast = 1.08f,
                    saturation = 1.16f, vibrance = 0.45f, hdrToneMap = true
                ),
                lut = LutFilterParams("vivid_hdr", "Vivid HDR", 0.62f),
                vfx = VfxParams(bloom = 0.14f)
            )
        ),
        StudioTemplatePreset(
            id = "tpl_night_ultra",
            title = "Night Ultra",
            subtitle = "Shadow Lift + Denoise + Tokyo Look",
            tag = "LOW LIGHT",
            accentHex = 0xFF38BDF8L,
            state = StudioEditState(
                adjustments = AdjustmentParams(
                    intensity = 1.0f, sharpness = 0.48f, denoise = 0.62f, contrast = 1.06f,
                    exposure = 0.22f, shadows = 0.45f, highlights = -0.25f, vibrance = 0.28f, hdrToneMap = true
                ),
                lut = LutFilterParams("tokyo_night", "Tokyo Night", 0.70f),
                vfx = VfxParams(bloom = 0.18f)
            )
        ),
        StudioTemplatePreset(
            id = "tpl_vintage_kodak",
            title = "Vintage Kodak",
            subtitle = "Warm Film + Grain + Vignette",
            tag = "RETRO",
            accentHex = 0xFFF59E0BL,
            state = StudioEditState(
                adjustments = AdjustmentParams(
                    intensity = 0.92f, sharpness = 0.28f, denoise = 0.15f, contrast = 1.05f,
                    warmth = 0.16f, blackPoint = 0.03f, hdrToneMap = false
                ),
                lut = LutFilterParams("vintage_kodak", "Vintage Kodak", 0.88f),
                vfx = VfxParams(vignette = 0.35f, filmGrain = 0.26f, bloom = 0.15f)
            )
        ),
        StudioTemplatePreset(
            id = "tpl_cyber_neon",
            title = "Cyber Neon",
            subtitle = "Neon LUT + Chromatic + Bloom",
            tag = "VFX",
            accentHex = 0xFFEC4899L,
            state = StudioEditState(
                adjustments = AdjustmentParams.AUTO_ENHANCE.copy(vibrance = 0.50f, contrast = 1.15f),
                lut = LutFilterParams("cyber_neon", "Cyber Neon", 0.85f),
                vfx = VfxParams(bloom = 0.34f, chromaticAberration = 0.22f, vignette = 0.24f)
            )
        ),
        StudioTemplatePreset(
            id = "tpl_portrait_glow",
            title = "Portrait Glow",
            subtitle = "Soft Bokeh + Skin Smooth + Warmth",
            tag = "AI FACE",
            accentHex = 0xFF28E07BL,
            state = StudioEditState(
                adjustments = AdjustmentParams(
                    intensity = 0.90f, sharpness = 0.32f, denoise = 0.35f, contrast = 1.03f,
                    warmth = 0.08f, vibrance = 0.22f, shadows = 0.18f, hdrToneMap = true
                ),
                lut = LutFilterParams("pastel_soft", "Pastel Soft", 0.52f),
                ai = AiSmartParams(portraitBlur = 0.45f, faceRetouch = 0.55f, eyeTeethClarity = 0.40f)
            )
        )
    )
}

fun estimateExportVideoMb(
    width: Int,
    height: Int,
    resPreset: ExportResPreset,
    fpsPreset: ExportFpsPreset,
    bitrateTier: BitrateTier,
    codec: CodecChoice,
    durationMs: Long
): Double {
    val short = min(width, height).coerceAtLeast(1)
    val scale = resPreset.shortSidePx.toDouble() / short.toDouble()
    val px = (width * scale) * (height * scale)
    val bps = px * fpsPreset.fps * bitrateTier.bpp * if (codec == CodecChoice.HEVC) 0.72 else 1.0
    val durSec = (durationMs / 1000.0).coerceAtLeast(1.0)
    return (bps / 8.0) * durSec / (1024.0 * 1024.0)
}

@Serializable
private data class LegacyPersistedDraftV1(
    val intensity: Float = 0.85f,
    val sharpness: Float = 0.35f,
    val denoise: Float = 0.20f,
    val contrast: Float = 1.04f,
    val saturation: Float = 1.06f,
    val warmth: Float = 0.0f,
    val lutId: String = "none",
    val lutIntensity: Float = 0.85f
)

object DraftPersistenceCodec {
    private val codecJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(state: StudioEditState): String = codecJson.encodeToString(state)

    fun decode(rawJson: String, trimStartMs: Long, trimEndMs: Long): StudioEditState {
        val v2 = runCatching {
            if (rawJson.contains("\"adjustments\"")) {
                codecJson.decodeFromString<StudioEditState>(rawJson)
            } else {
                null
            }
        }.getOrNull()
        if (v2 != null) {
            return v2.copy(
                trimStartMs = trimStartMs,
                trimEndMs = trimEndMs
            )
        }
        val legacy = runCatching { codecJson.decodeFromString<LegacyPersistedDraftV1>(rawJson) }
            .getOrDefault(LegacyPersistedDraftV1())
        return StudioEditState(
            adjustments = AdjustmentParams(
                intensity = legacy.intensity,
                sharpness = legacy.sharpness,
                denoise = legacy.denoise,
                contrast = legacy.contrast,
                saturation = legacy.saturation,
                warmth = legacy.warmth
            ),
            lut = LutFilterParams(selectedId = legacy.lutId, intensity = legacy.lutIntensity),
            trimStartMs = trimStartMs,
            trimEndMs = trimEndMs
        )
    }
}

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
