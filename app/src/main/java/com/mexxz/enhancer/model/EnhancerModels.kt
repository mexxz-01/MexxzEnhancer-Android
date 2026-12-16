package com.mexxz.enhancer.model

import android.net.Uri
import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

@Serializable
enum class ScaleAspectMode(val label: String, val ratio: Float?) {
    SOURCE("Source", null),
    RATIO_16_9("16:9", 16f / 9f),
    RATIO_9_16("9:16", 9f / 16f),
    RATIO_1_1("1:1", 1f)
}

enum class UpscaleTarget(val label: String, val scale: Float, val shortSidePx: Int?) {
    X1("Original", 1f, null),
    X2("2x", 2f, null),
    X4("4x", 4f, null),
    P720("720p", 1f, 720),
    P1080("1080p", 1f, 1080),
    P1440("1440p", 1f, 1440),
    P2160("4K", 1f, 2160)
}

enum class QualityMode(val label: String) {
    FAST("Fast (FP16 / NPU)"),
    BEST("Best (FP32 / Accurate)")
}

enum class InterpMultiplier(val factor: Int, val label: String) {
    X2(2, "2x"),
    X3(3, "3x"),
    X4(4, "4x")
}

enum class CompareMode(val label: String) {
    SPLIT("Split"),
    ORIGINAL("Original"),
    ENHANCED("Enhanced")
}

enum class ParamMode(val label: String) {
    AUTO("Auto"),
    MANUAL("Manual"),
    AI_STUDIO("AI Enhanced")
}

enum class ContainerFormat(val ext: String, val label: String) {
    MP4("mp4", "MP4"),
    MKV("mkv", "MKV")
}

enum class OutputFormatPreset(
    val label: String,
    val mimeType: String,
    val isHardware: Boolean,
    val is10Bit: Boolean
) {
    H264_HIGH_HW("H.264 High (HW)", "video/avc", true, false),
    H265_MAIN_HW("H.265 Main (HW)", "video/hevc", true, false),
    H265_MAIN10_HW("H.265 Main10 (10-bit)", "video/hevc", true, true),
    AV1_HW("AV1 (HW/SW)", "video/av01", true, false)
}

@Immutable
data class EnhancementSliders(
    val recoverDetails: Int = 50,
    val revertCompression: Int = 50,
    val sharpen: Int = 50,
    val reduceNoise: Int = 30,
    val deblur: Int = 20,
    val dehalo: Int = 5,
    val recoverOriginal: Int = 0
) {
    fun toNormalizedFloatArray(): FloatArray = floatArrayOf(
        recoverDetails / 100f,
        revertCompression / 100f,
        sharpen / 100f,
        reduceNoise / 100f,
        deblur / 100f,
        dehalo / 100f,
        recoverOriginal / 100f
    )

    companion object {
        val AUTO_PRESET = EnhancementSliders()
        val ZERO = EnhancementSliders(0, 0, 0, 0, 0, 0, 0)
    }
}

data class AiMasteringResult(
    val ok: Boolean,
    val critique: String,
    val sliders: EnhancementSliders,
    val contrast: Float = 1.0f,
    val saturation: Float = 1.0f,
    val recommendHdr: Boolean = false,
    val presetName: String = "AI Mastered",
    val error: String? = null
)

@Immutable
data class AiPresetCard(
    val id: String,
    val name: String,
    val sliders: EnhancementSliders,
    val contrast: Float = 1.0f,
    val saturation: Float = 1.0f,
    val hdr: Boolean = false,
    val critique: String = ""
)

@Immutable
data class VideoQueueItem(
    val id: String,
    val uri: Uri,
    val name: String,
    val width: Int,
    val height: Int,
    val codedWidth: Int = width,
    val codedHeight: Int = height,
    val rotationDegrees: Int = 0,
    val fps: Float,
    val durationMs: Long,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = durationMs,
    val hasAudio: Boolean,
    val mimeType: String,
    val thumbnailPath: String? = null,
    val timelineThumbs: List<String> = emptyList(),
    val waveformPeaks: List<Float> = emptyList()
) {
    val activeDurationMs: Long
        get() = (trimEndMs - trimStartMs).coerceAtLeast(200L)

    val estimatedFrames: Int
        get() = max(1, ((activeDurationMs / 1000.0) * fps).roundToInt())
}

@Immutable
data class StageTimesSummary(
    val decodeMs: Double = 0.0,
    val enhanceMs: Double = 0.0,
    val interpMs: Double = 0.0,
    val encodeMs: Double = 0.0,
    val bottleneck: String = "balanced"
)

@Immutable
data class JobProgress(
    val running: Boolean = false,
    val paused: Boolean = false,
    val phase: String = "Ready",
    val detail: String = "",
    val framesDone: Int = 0,
    val framesTotal: Int = 0,
    val fps: Float = 0f,
    val etaSeconds: Long = -1L,
    val outputUri: Uri? = null,
    val outputDisplayPath: String? = null,
    val error: String? = null,
    val cancelled: Boolean = false,
    val stageTimes: StageTimesSummary = StageTimesSummary()
) {
    val fraction: Float
        get() = if (framesTotal > 0) (framesDone.toFloat() / framesTotal.toFloat()).coerceIn(0f, 1f) else 0f
}

@Immutable
data class GpuCapabilities(
    val socModel: String,
    val glRenderer: String,
    val glVendor: String,
    val totalRamBytes: Long,
    val availRamBytes: Long,
    val hardwareEncoders: List<String>,
    val supportsHevc10Bit: Boolean,
    val supportsAv1: Boolean,
    val ortProviders: List<String>,
    val recommendedRuntime: String
)

enum class ModelKind(val label: String) {
    ENHANCE("Upscale / Enhance"),
    INTERP("Frame Generation")
}

@Immutable
data class ModelCatalogEntry(
    val id: String,
    val name: String,
    val family: String,
    val kind: ModelKind,
    val scale: Int,
    val tileW: Int,
    val tileH: Int,
    val precision: String,
    val bytes: Long,
    val sha256: String,
    val url: String,
    val localPath: String? = null,
    val isBuiltInFallback: Boolean = false
) {
    val isInstalled: Boolean get() = localPath != null
}

@Immutable
data class AppUpdateInfo(
    val latestVersion: String,
    val tagName: String,
    val releaseNotes: String,
    val apkName: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long
)

@Immutable
data class UpdateDialogState(
    val isChecking: Boolean = false,
    val updateInfo: AppUpdateInfo? = null,
    val isDownloading: Boolean = false,
    val progress: Float = 0f,
    val bytesStatus: String = "",
    val downloadedApk: File? = null,
    val needsInstallPermission: Boolean = false,
    val errorMessage: String? = null,
    val statusNote: String? = null
)

enum class AppScreen {
    HOME,
    EDITOR
}

@Immutable
data class ProjectDraft(
    val id: String,
    val title: String,
    val uriString: String,
    val width: Int,
    val height: Int,
    val fps: Float,
    val durationMs: Long,
    val trimStartMs: Long,
    val trimEndMs: Long,
    val thumbnailPath: String?,
    val upscaleTarget: UpscaleTarget,
    val aspectMode: ScaleAspectMode,
    val interpEnabled: Boolean,
    val interpMultiplier: InterpMultiplier,
    val enhancementsEnabled: Boolean,
    val sliders: EnhancementSliders,
    val contrast: Float,
    val saturation: Float,
    val sdrToHdr: Boolean,
    val aiPresetBadge: String,
    val updatedAtMs: Long
)
