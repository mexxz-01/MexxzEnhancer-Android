package com.mexxz.enhancer.core.media

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.mexxz.enhancer.app.DiagnosticsExporter
import com.mexxz.enhancer.app.FormatPresets
import com.mexxz.enhancer.core.gl.MexxzGlEffect
import com.mexxz.enhancer.core.gl.ShaderUniformSnapshot
import com.mexxz.enhancer.core.model.ActiveMediaItem
import com.mexxz.enhancer.core.model.AudioParams
import com.mexxz.enhancer.core.model.StudioExportConfig
import com.mexxz.enhancer.core.model.StudioExportProgress
import com.mexxz.enhancer.model.ScaleAspectMode
import com.mexxz.enhancer.service.EnhancementJobService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileInputStream
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Unified AndroidX Media3 playback & export engine sharing the exact same
 * GLSL shader chain (MexxzGlEffect) and AudioProcessor (MexxzAudioProcessor).
 */
@UnstableApi
class VideoMedia3Engine(
    private val context: Context,
    private val snapshotProvider: () -> ShaderUniformSnapshot
) {
    val audioProcessor = MexxzAudioProcessor()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val renderersFactory = object : DefaultRenderersFactory(context) {
        override fun buildAudioSink(
            context: Context,
            enableFloatOutput: Boolean,
            enableAudioTrackPlaybackParams: Boolean
        ): AudioSink {
            return DefaultAudioSink.Builder(context)
                .setAudioProcessors(arrayOf(audioProcessor))
                .build()
        }
    }

    val player: ExoPlayer = ExoPlayer.Builder(context, renderersFactory).build().apply {
        repeatMode = Player.REPEAT_MODE_ALL
        setSeekParameters(SeekParameters.CLOSEST_SYNC)
        setVideoEffects(listOf(MexxzGlEffect(snapshotProvider, isPreview = true)))
    }

    private var activeTransformer: Transformer? = null
    private var pollJob: Job? = null
    private var lastPauseRefreshMs = 0L

    private val _exportProgress = MutableStateFlow(StudioExportProgress())
    val exportProgress: StateFlow<StudioExportProgress> = _exportProgress.asStateFlow()

    fun loadVideo(item: ActiveMediaItem) {
        audioProcessor.totalDurationSec = (item.durationMs / 1000f).coerceAtLeast(0.5f)
        player.setMediaItem(MediaItem.fromUri(item.uri))
        player.prepare()
        player.playWhenReady = false
    }

    fun updateAudioParams(audio: AudioParams) {
        audioProcessor.params = audio
    }

    /**
     * Requests an updated frame while paused without recreating ExoPlayer.
     */
    fun notifyUniformsChanged() {
        if (!player.isPlaying && player.playbackState != Player.STATE_IDLE) {
            val now = android.os.SystemClock.elapsedRealtime()
            if (now - lastPauseRefreshMs >= 75L) {
                lastPauseRefreshMs = now
                player.seekTo(player.currentPosition)
            }
        }
    }

    fun startMp4Export(
        item: ActiveMediaItem,
        exportCfg: StudioExportConfig,
        aspectMode: ScaleAspectMode,
        trimStartMs: Long,
        trimEndMs: Long
    ) {
        cancelExport()
        player.pause()

        val tempOut = File(context.cacheDir, "mexxz_tr_${System.currentTimeMillis()}.mp4")
        val cropRect = FormatPresets.computeCropRect(item.width, item.height, aspectMode)
        val srcW = cropRect[2].coerceAtLeast(2)
        val srcH = cropRect[3].coerceAtLeast(2)
        val shortSide = min(srcW, srcH).toFloat()
        val scale = exportCfg.resPreset.shortSidePx.toFloat() / shortSide
        val outW = FormatPresets.even((srcW * scale).roundToInt()).coerceAtMost(4096)
        val outH = FormatPresets.even((srcH * scale).roundToInt()).coerceAtMost(4096)

        val clipBuilder = MediaItem.Builder().setUri(item.uri)
        if (trimStartMs > 0L || (trimEndMs in (trimStartMs + 250L) until item.durationMs)) {
            clipBuilder.setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(trimStartMs.coerceAtLeast(0L))
                    .setEndPositionMs(trimEndMs.coerceAtLeast(trimStartMs + 250L))
                    .build()
            )
        }

        val exportAudio = MexxzAudioProcessor().apply {
            params = audioProcessor.params
            val activeDurMs = if (trimEndMs > trimStartMs) trimEndMs - trimStartMs else item.durationMs
            totalDurationSec = (activeDurMs / 1000f).coerceAtLeast(0.5f)
        }

        val effectsList = mutableListOf<Effect>()
        effectsList += Presentation.createForWidthAndHeight(
            outW,
            outH,
            Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
        )
        effectsList += MexxzGlEffect(snapshotProvider, isPreview = false)

        val edited = EditedMediaItem.Builder(clipBuilder.build())
            .setEffects(Effects(listOf(exportAudio), effectsList))
            .setFrameRate(exportCfg.fpsPreset.fps)
            .build()

        _exportProgress.value = StudioExportProgress(
            running = true,
            progress = 0f,
            phase = "Preparing Media3 Transformer (${outW}×${outH})..."
        )
        EnhancementJobService.update(context, "Mexxz Enhancer", "Exporting ${item.name}...", 0)

        val transformer = Transformer.Builder(context)
            .setLooper(Looper.getMainLooper())
            .setVideoMimeType(exportCfg.codec.mime)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    pollJob?.cancel()
                    activeTransformer = null
                    scope.launch(Dispatchers.IO) {
                        val savedUri = publishVideoToMediaStore(tempOut, item.name)
                        tempOut.delete()
                        EnhancementJobService.stop(context)
                        _exportProgress.value = StudioExportProgress(
                            running = false,
                            progress = 1f,
                            phase = "Export Complete",
                            outputUri = savedUri,
                            outputPath = "Movies/MexxzEnhancer"
                        )
                    }
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    pollJob?.cancel()
                    activeTransformer = null
                    tempOut.delete()
                    EnhancementJobService.stop(context)
                    DiagnosticsExporter.log("transformer", "Export error: ${exportException.message}")
                    _exportProgress.value = StudioExportProgress(
                        running = false,
                        progress = 0f,
                        phase = "Export Failed",
                        error = exportException.message ?: "Transformer error"
                    )
                }
            })
            .build()

        activeTransformer = transformer
        transformer.start(edited, tempOut.absolutePath)

        val holder = ProgressHolder()
        pollJob = scope.launch {
            while (isActive && activeTransformer === transformer) {
                val state = transformer.getProgress(holder)
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                    val frac = (holder.progress / 100f).coerceIn(0f, 0.99f)
                    _exportProgress.value = StudioExportProgress(
                        running = true,
                        progress = frac,
                        phase = "Rendering ${exportCfg.resPreset.label} · ${exportCfg.codec.label} (${holder.progress}%)"
                    )
                    EnhancementJobService.update(
                        context,
                        "Mexxz Enhancer",
                        "Rendering ${outW}×${outH} (${holder.progress}%)",
                        holder.progress
                    )
                }
                delay(150L)
            }
        }
    }

    fun cancelExport() {
        pollJob?.cancel()
        pollJob = null
        Handler(Looper.getMainLooper()).post {
            runCatching { activeTransformer?.cancel() }
            activeTransformer = null
        }
        EnhancementJobService.stop(context)
        if (_exportProgress.value.running) {
            _exportProgress.value = StudioExportProgress(running = false, phase = "Cancelled")
        }
    }

    fun resetExportState() {
        if (!_exportProgress.value.running) {
            _exportProgress.value = StudioExportProgress()
        }
    }

    fun release() {
        cancelExport()
        player.release()
    }

    private fun publishVideoToMediaStore(srcFile: File, origName: String): Uri? {
        if (!srcFile.exists()) return null
        val base = origName.substringBeforeLast('.')
        val outName = "${base}_mexxz_${System.currentTimeMillis()}.mp4"
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, outName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/MexxzEnhancer")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        resolver.openOutputStream(uri)?.use { out ->
            FileInputStream(srcFile).use { inp -> inp.copyTo(out, 64 * 1024) }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Video.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
        return uri
    }
}
