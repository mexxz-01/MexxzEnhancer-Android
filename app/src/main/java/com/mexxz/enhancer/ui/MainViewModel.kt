package com.mexxz.enhancer.ui

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.view.Surface
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import com.mexxz.enhancer.ai.AiStudioClient
import com.mexxz.enhancer.app.AppUpdater
import com.mexxz.enhancer.app.DiagnosticsExporter
import com.mexxz.enhancer.app.DraftRepository
import com.mexxz.enhancer.app.FormatPresets
import com.mexxz.enhancer.app.FrameAnalyzer
import com.mexxz.enhancer.app.GpuCapabilityProbe
import com.mexxz.enhancer.engine.PipelineRequest
import com.mexxz.enhancer.engine.PreviewGlRenderer
import com.mexxz.enhancer.engine.VideoPipeline
import com.mexxz.enhancer.model.AiPresetCard
import com.mexxz.enhancer.model.AppScreen
import com.mexxz.enhancer.model.CompareMode
import com.mexxz.enhancer.model.ContainerFormat
import com.mexxz.enhancer.model.EnhancementSliders
import com.mexxz.enhancer.model.GpuCapabilities
import com.mexxz.enhancer.model.InterpMultiplier
import com.mexxz.enhancer.model.JobProgress
import com.mexxz.enhancer.model.ModelCatalogEntry
import com.mexxz.enhancer.model.ModelKind
import com.mexxz.enhancer.model.OutputFormatPreset
import com.mexxz.enhancer.model.ParamMode
import com.mexxz.enhancer.model.ProjectDraft
import com.mexxz.enhancer.model.QualityMode
import com.mexxz.enhancer.model.ScaleAspectMode
import com.mexxz.enhancer.model.UpdateDialogState
import com.mexxz.enhancer.model.UpscaleTarget
import com.mexxz.enhancer.model.VideoQueueItem
import com.mexxz.enhancer.service.EnhancementJobService
import com.mexxz.enhancer.vault.ModelVault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

@Immutable
data class MainUiState(
    val currentScreen: AppScreen = AppScreen.HOME,
    val drafts: List<ProjectDraft> = emptyList(),
    val queue: List<VideoQueueItem> = emptyList(),
    val selectedIndex: Int = -1,
    val compareMode: CompareMode = CompareMode.SPLIT,
    val splitPosition: Float = 0.5f,
    val isPlaying: Boolean = false,
    val upscaleTarget: UpscaleTarget = UpscaleTarget.X1,
    val aspectMode: ScaleAspectMode = ScaleAspectMode.SOURCE,
    val qualityMode: QualityMode = QualityMode.FAST,
    val interpEnabled: Boolean = false,
    val interpMultiplier: InterpMultiplier = InterpMultiplier.X2,
    val enhancementsEnabled: Boolean = true,
    val paramMode: ParamMode = ParamMode.AUTO,
    val sliders: EnhancementSliders = EnhancementSliders.AUTO_PRESET,
    val contrast: Float = 1.0f,
    val saturation: Float = 1.0f,
    val isAnalyzing: Boolean = false,
    val sdrToHdr: Boolean = false,
    val outputPreset: OutputFormatPreset = OutputFormatPreset.H265_MAIN_HW,
    val container: ContainerFormat = ContainerFormat.MP4,
    val bitrateText: String = "",
    val copyAudio: Boolean = true,
    val models: List<ModelCatalogEntry> = emptyList(),
    val selectedEnhanceModelId: String = ModelVault.BUILTIN_GPU_ENHANCER_ID,
    val gpu: GpuCapabilities? = null,
    val jobProgress: JobProgress = JobProgress(),
    // Google AI Studio / AI Enhanced state
    val aiEnhancedEnabled: Boolean = false,
    val aiApiKey: String = "",
    val aiModelId: String = "gemini-3.5-flash-lite",
    val availableAiModels: List<String> = AiStudioClient.AVAILABLE_MODELS,
    val aiPrompt: String = "Cinema crisp mastering: remove compression blocks, recover natural detail, balanced color",
    val aiKeyStatus: String = "",
    val aiKeyVerified: Boolean = false,
    val isTestingAiKey: Boolean = false,
    val isAiMastering: Boolean = false,
    val aiCritique: String = "",
    val aiPresetBadge: String = "",
    val savedAiPresets: List<AiPresetCard> = emptyList(),
    val updateState: UpdateDialogState = UpdateDialogState()
) {
    val activeItem: VideoQueueItem?
        get() = queue.getOrNull(selectedIndex)
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val _state = MutableStateFlow(MainUiState())
    val state: StateFlow<MainUiState> = _state.asStateFlow()

    // Isolated high-frequency flows prevent full-screen Compose recomposition during playback/scrub
    private val _playbackPositionMs = MutableStateFlow(0L)
    val playbackPositionMs: StateFlow<Long> = _playbackPositionMs.asStateFlow()

    private val _playbackDurationMs = MutableStateFlow(0L)
    val playbackDurationMs: StateFlow<Long> = _playbackDurationMs.asStateFlow()

    private val _thumbBitmaps = MutableStateFlow<Map<String, ImageBitmap>>(emptyMap())
    val thumbBitmaps: StateFlow<Map<String, ImageBitmap>> = _thumbBitmaps.asStateFlow()

    val player: ExoPlayer = ExoPlayer.Builder(application).build()
    private val cancelFlag = AtomicBoolean(false)
    private val pauseFlag = AtomicBoolean(false)
    private var activeExportJob: Job? = null
    private var previewRenderer: PreviewGlRenderer? = null
    private var requestGlRender: (() -> Unit)? = null

    init {
        DiagnosticsExporter.log("boot", "Mexxz Enhancer Android initializing")
        val aiCfg = AiStudioClient.loadConfig(application)
        val savedPresets = AiStudioClient.loadPresetCards(application)
        val loadedDrafts = DraftRepository.loadDrafts(application)
        _state.update {
            it.copy(
                drafts = loadedDrafts,
                aiApiKey = aiCfg.apiKey,
                aiModelId = aiCfg.modelId,
                aiEnhancedEnabled = aiCfg.enabled,
                aiPrompt = aiCfg.prompt,
                aiKeyStatus = if (aiCfg.hasKey) "Key saved (${aiCfg.modelId})" else "No API key configured",
                savedAiPresets = savedPresets
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            val map = HashMap<String, ImageBitmap>()
            loadedDrafts.forEach { d ->
                val p = d.thumbnailPath ?: return@forEach
                if (File(p).exists()) {
                    runCatching {
                        android.graphics.BitmapFactory.decodeFile(p)?.asImageBitmap()?.let { map[p] = it }
                    }
                }
            }
            if (map.isNotEmpty()) _thumbBitmaps.update { it + map }
        }
        checkForUpdates(manual = false)

        player.repeatMode = Player.REPEAT_MODE_ALL
        player.setSeekParameters(SeekParameters.CLOSEST_SYNC)
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _state.update { it.copy(isPlaying = isPlaying) }
            }
        })

        viewModelScope.launch(Dispatchers.Default) {
            val gpu = GpuCapabilityProbe.probe(getApplication())
            val models = ModelVault.listModels(getApplication())
            DiagnosticsExporter.log("gpu", "SoC=${gpu.socModel}, GL=${gpu.glRenderer}, Runtime=${gpu.recommendedRuntime}")
            _state.update {
                it.copy(
                    gpu = gpu,
                    models = models,
                    outputPreset = if (gpu.supportsHevc10Bit) OutputFormatPreset.H265_MAIN10_HW else OutputFormatPreset.H264_HIGH_HW
                )
            }
        }

        viewModelScope.launch {
            while (true) {
                if (player.playbackState != Player.STATE_IDLE && player.isPlaying) {
                    val pos = player.currentPosition.coerceAtLeast(0L)
                    val dur = player.duration.coerceAtLeast(_state.value.activeItem?.durationMs ?: 0L)
                    if (pos != _playbackPositionMs.value) _playbackPositionMs.value = pos
                    if (dur != _playbackDurationMs.value) _playbackDurationMs.value = dur
                }
                delay(80)
            }
        }
    }

    fun attachPreviewRenderer(renderer: PreviewGlRenderer, invalidate: () -> Unit) {
        previewRenderer = renderer
        requestGlRender = invalidate
        syncRendererState()
    }

    fun onPreviewSurfaceReady(surface: Surface) {
        viewModelScope.launch(Dispatchers.Main) {
            player.setVideoSurface(surface)
            requestGlRender?.invoke()
        }
    }

    fun handleIncomingIntent(uris: List<Uri>, deepLinkHost: String?) {
        if (uris.isNotEmpty()) {
            addVideos(uris, openEditor = true)
            return
        }
        when (deepLinkHost?.lowercase()) {
            "edit" -> openEditor()
            "ai-master" -> {
                _state.update { it.copy(aiEnhancedEnabled = true, currentScreen = AppScreen.EDITOR) }
            }
            "home" -> openHome()
        }
    }

    fun openHome() {
        player.pause()
        saveActiveDraft()
        _state.update { it.copy(currentScreen = AppScreen.HOME) }
    }

    fun openEditor() {
        _state.update { it.copy(currentScreen = AppScreen.EDITOR) }
    }

    fun openDraft(draft: ProjectDraft) {
        val uri = runCatching { Uri.parse(draft.uriString) }.getOrNull() ?: return
        _state.update { cur ->
            cur.copy(
                currentScreen = AppScreen.EDITOR,
                upscaleTarget = draft.upscaleTarget,
                aspectMode = draft.aspectMode,
                interpEnabled = draft.interpEnabled,
                interpMultiplier = draft.interpMultiplier,
                enhancementsEnabled = draft.enhancementsEnabled,
                sliders = draft.sliders,
                contrast = draft.contrast,
                saturation = draft.saturation,
                sdrToHdr = draft.sdrToHdr,
                aiPresetBadge = draft.aiPresetBadge
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = getApplication<Application>()
            runCatching { probeVideoUri(ctx, uri) }
                .onSuccess { probed ->
                    val restored = probed.copy(
                        trimStartMs = draft.trimStartMs.coerceIn(0L, probed.durationMs.coerceAtLeast(1L)),
                        trimEndMs = draft.trimEndMs.coerceIn(200L, probed.durationMs.coerceAtLeast(200L))
                    )
                    _state.update { cur ->
                        cur.copy(queue = listOf(restored), selectedIndex = 0)
                    }
                    withContext(Dispatchers.Main) {
                        loadInPlayer(restored)
                    }
                }
                .onFailure {
                    DiagnosticsExporter.log("draft", "Failed reopening draft URI: ${it.message}")
                }
        }
    }

    fun deleteDraft(id: String) {
        val updated = DraftRepository.deleteDraft(getApplication(), id)
        _state.update { it.copy(drafts = updated) }
    }

    fun saveActiveDraft() {
        val st = _state.value
        val item = st.activeItem ?: return
        val draft = ProjectDraft(
            id = item.id,
            title = item.name,
            uriString = item.uri.toString(),
            width = item.width,
            height = item.height,
            fps = item.fps,
            durationMs = item.durationMs,
            trimStartMs = item.trimStartMs,
            trimEndMs = item.trimEndMs,
            thumbnailPath = item.thumbnailPath,
            upscaleTarget = st.upscaleTarget,
            aspectMode = st.aspectMode,
            interpEnabled = st.interpEnabled,
            interpMultiplier = st.interpMultiplier,
            enhancementsEnabled = st.enhancementsEnabled,
            sliders = st.sliders,
            contrast = st.contrast,
            saturation = st.saturation,
            sdrToHdr = st.sdrToHdr,
            aiPresetBadge = st.aiPresetBadge,
            updatedAtMs = System.currentTimeMillis()
        )
        val updated = DraftRepository.upsertDraft(getApplication(), draft)
        _state.update { it.copy(drafts = updated) }
    }

    fun addVideos(uris: List<Uri>, openEditor: Boolean = true) {
        if (uris.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = getApplication<Application>()
            val added = mutableListOf<VideoQueueItem>()
            for (uri in uris) {
                runCatching {
                    ctx.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                runCatching { probeVideoUri(ctx, uri) }
                    .onSuccess { added += it }
                    .onFailure { DiagnosticsExporter.log("media", "Import failed: ${it.message}") }
            }
            if (added.isNotEmpty()) {
                _state.update { cur ->
                    val merged = cur.queue + added
                    val newIdx = if (cur.selectedIndex < 0) 0 else cur.selectedIndex
                    cur.copy(
                        queue = merged,
                        selectedIndex = newIdx,
                        currentScreen = if (openEditor) AppScreen.EDITOR else cur.currentScreen
                    )
                }
                val active = _state.value.activeItem
                if (active != null) {
                    withContext(Dispatchers.Main) {
                        if (player.mediaItemCount == 0 || curHasNewFirst(added, active)) {
                            loadInPlayer(active)
                        }
                    }
                    saveActiveDraft()
                }
            }
        }
    }

    private fun curHasNewFirst(added: List<VideoQueueItem>, active: VideoQueueItem): Boolean =
        added.any { it.id == active.id }

    fun selectVideo(index: Int) {
        val item = _state.value.queue.getOrNull(index) ?: return
        _state.update { it.copy(selectedIndex = index) }
        loadInPlayer(item)
    }

    fun removeVideo(index: Int) {
        val prevActiveId = _state.value.activeItem?.id
        _state.update { cur ->
            val list = cur.queue.toMutableList()
            if (index !in list.indices) return@update cur
            list.removeAt(index)
            val newIdx = when {
                list.isEmpty() -> -1
                cur.selectedIndex >= list.size -> list.lastIndex
                else -> cur.selectedIndex
            }
            cur.copy(queue = list, selectedIndex = newIdx)
        }
        val active = _state.value.activeItem
        if (active == null) {
            player.stop()
            player.clearMediaItems()
        } else if (active.id != prevActiveId) {
            loadInPlayer(active)
        }
    }

    private fun loadInPlayer(item: VideoQueueItem) {
        syncRendererState(overrideItem = item)
        _playbackPositionMs.value = 0L
        _playbackDurationMs.value = item.durationMs.coerceAtLeast(1L)
        player.setMediaItem(MediaItem.fromUri(item.uri))
        player.prepare()
        player.playWhenReady = false
        requestGlRender?.invoke()
    }

    fun togglePlayPause() {
        if (player.isPlaying) player.pause() else player.play()
    }

    fun seekTo(ms: Long) {
        val item = _state.value.activeItem
        val bounded = if (item != null) ms.coerceIn(0L, item.durationMs.coerceAtLeast(1L)) else ms.coerceAtLeast(0L)
        _playbackPositionMs.value = bounded
        player.seekTo(bounded)
        requestGlRender?.invoke()
    }

    fun updateTrimRange(trimStartMs: Long, trimEndMs: Long) {
        val idx = _state.value.selectedIndex
        val item = _state.value.activeItem ?: return
        val maxDur = item.durationMs.coerceAtLeast(500L)
        val safeStart = trimStartMs.coerceIn(0L, maxDur - 400L)
        val safeEnd = trimEndMs.coerceIn(safeStart + 400L, maxDur)
        _state.update { cur ->
            val list = cur.queue.toMutableList()
            if (idx !in list.indices) return@update cur
            list[idx] = list[idx].copy(trimStartMs = safeStart, trimEndMs = safeEnd)
            cur.copy(queue = list)
        }
    }

    fun setCompareMode(mode: CompareMode) {
        _state.update { it.copy(compareMode = mode) }
        syncRendererState()
    }

    fun setSplitPosition(pos: Float) {
        _state.update { it.copy(splitPosition = pos.coerceIn(0f, 1f)) }
        syncRendererState()
    }

    fun setUpscaleTarget(target: UpscaleTarget) {
        _state.update { cur ->
            val lockEnhance = target != UpscaleTarget.X1
            cur.copy(
                upscaleTarget = target,
                enhancementsEnabled = if (lockEnhance) true else cur.enhancementsEnabled
            )
        }
        syncRendererState()
    }

    fun setAspectMode(mode: ScaleAspectMode) {
        _state.update { it.copy(aspectMode = mode) }
        syncRendererState()
    }

    fun setQualityMode(mode: QualityMode) {
        _state.update { it.copy(qualityMode = mode) }
    }

    fun setInterpEnabled(enabled: Boolean) {
        _state.update { it.copy(interpEnabled = enabled) }
    }

    fun setInterpMultiplier(mult: InterpMultiplier) {
        _state.update { it.copy(interpMultiplier = mult) }
    }

    fun setEnhancementsEnabled(enabled: Boolean) {
        _state.update { cur ->
            if (!enabled && cur.upscaleTarget != UpscaleTarget.X1) return@update cur
            cur.copy(enhancementsEnabled = enabled)
        }
        syncRendererState()
    }

    fun setParamMode(mode: ParamMode) {
        _state.update { cur ->
            val sliders = if (mode == ParamMode.AUTO) EnhancementSliders.AUTO_PRESET else cur.sliders
            val c = if (mode == ParamMode.AUTO) 1.0f else cur.contrast
            val s = if (mode == ParamMode.AUTO) 1.0f else cur.saturation
            cur.copy(paramMode = mode, sliders = sliders, contrast = c, saturation = s)
        }
        syncRendererState()
    }

    fun updateSliders(sliders: EnhancementSliders) {
        _state.update { it.copy(paramMode = ParamMode.MANUAL, sliders = sliders) }
        syncRendererState()
    }

    fun updateColorGrade(contrast: Float, saturation: Float) {
        _state.update {
            it.copy(
                contrast = contrast.coerceIn(0.80f, 1.30f),
                saturation = saturation.coerceIn(0.80f, 1.35f)
            )
        }
        syncRendererState()
    }

    fun resetSliders() {
        _state.update {
            it.copy(
                paramMode = ParamMode.AUTO,
                sliders = EnhancementSliders.AUTO_PRESET,
                contrast = 1.0f,
                saturation = 1.0f,
                aiCritique = "",
                aiPresetBadge = ""
            )
        }
        syncRendererState()
    }

    fun analyzeActiveVideo() {
        val item = _state.value.activeItem ?: return
        if (_state.value.isAnalyzing) return
        _state.update { it.copy(isAnalyzing = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val est = FrameAnalyzer.estimateForVideo(getApplication(), item.uri, item.durationMs)
            _state.update {
                it.copy(
                    isAnalyzing = false,
                    paramMode = ParamMode.MANUAL,
                    enhancementsEnabled = true,
                    sliders = est
                )
            }
            syncRendererState()
        }
    }

    // ---- Google AI Studio API Key & AI Enhanced Mastering ----

    fun setAiEnhancedEnabled(enabled: Boolean) {
        _state.update {
            it.copy(
                aiEnhancedEnabled = enabled,
                enhancementsEnabled = if (enabled) true else it.enhancementsEnabled,
                paramMode = if (enabled) ParamMode.AI_STUDIO else it.paramMode
            )
        }
        saveAiConfig()
        syncRendererState()
    }

    fun setAiApiKey(key: String) {
        _state.update { it.copy(aiApiKey = key, aiKeyVerified = false) }
        saveAiConfig()
    }

    fun setAiModelId(modelId: String) {
        _state.update { it.copy(aiModelId = modelId, aiKeyVerified = false) }
        saveAiConfig()
    }

    fun setAiPrompt(prompt: String) {
        _state.update { it.copy(aiPrompt = prompt) }
        saveAiConfig()
    }

    fun verifyAiKey() {
        val st = _state.value
        if (st.isTestingAiKey) return
        saveAiConfig()
        _state.update { it.copy(isTestingAiKey = true, aiKeyStatus = "Verifying & discovering Gemini models...") }
        viewModelScope.launch(Dispatchers.IO) {
            val res = AiStudioClient.verifyKeyAndDiscover(st.aiApiKey, st.aiModelId)
            _state.update {
                it.copy(
                    isTestingAiKey = false,
                    aiKeyVerified = res.ok,
                    aiModelId = res.activeModelId,
                    availableAiModels = res.models,
                    aiKeyStatus = res.message
                )
            }
            if (res.ok) saveAiConfig()
        }
    }

    fun masterWithAiStudio() {
        val st = _state.value
        val item = st.activeItem ?: return
        if (st.isAiMastering) return
        saveAiConfig()
        _state.update { it.copy(isAiMastering = true, aiCritique = "Scanning 3 keyframes with ${st.aiModelId}...") }
        viewModelScope.launch(Dispatchers.IO) {
            val res = AiStudioClient.analyzeVideoWithAi(
                context = getApplication(),
                uri = item.uri,
                durationMs = item.durationMs,
                apiKey = st.aiApiKey,
                modelId = st.aiModelId,
                userPrompt = st.aiPrompt,
                trimStartMs = item.trimStartMs,
                trimEndMs = item.trimEndMs,
                multiFrame = true
            )
            if (res.ok) {
                val card = AiPresetCard(
                    id = UUID.randomUUID().toString(),
                    name = res.presetName,
                    sliders = res.sliders,
                    contrast = res.contrast,
                    saturation = res.saturation,
                    hdr = res.recommendHdr,
                    critique = res.critique
                )
                val updatedPresets = AiStudioClient.savePresetCard(getApplication(), card)
                _state.update { cur ->
                    val nextHdr = res.recommendHdr
                    val nextPreset = if (nextHdr && cur.gpu?.supportsHevc10Bit == true) {
                        OutputFormatPreset.H265_MAIN10_HW
                    } else {
                        cur.outputPreset
                    }
                    cur.copy(
                        isAiMastering = false,
                        aiEnhancedEnabled = true,
                        aiKeyVerified = true,
                        aiKeyStatus = "Connected (${cur.aiModelId})",
                        enhancementsEnabled = true,
                        paramMode = ParamMode.AI_STUDIO,
                        sliders = res.sliders,
                        contrast = res.contrast,
                        saturation = res.saturation,
                        sdrToHdr = nextHdr,
                        outputPreset = nextPreset,
                        aiCritique = res.critique,
                        aiPresetBadge = res.presetName,
                        savedAiPresets = updatedPresets
                    )
                }
                syncRendererState()
            } else {
                _state.update {
                    it.copy(
                        isAiMastering = false,
                        aiCritique = res.error ?: "AI mastering failed"
                    )
                }
            }
        }
    }

    fun applyPresetCard(card: AiPresetCard) {
        _state.update { cur ->
            cur.copy(
                enhancementsEnabled = true,
                aiEnhancedEnabled = true,
                paramMode = ParamMode.AI_STUDIO,
                sliders = card.sliders,
                contrast = card.contrast,
                saturation = card.saturation,
                sdrToHdr = card.hdr,
                aiPresetBadge = card.name,
                aiCritique = card.critique
            )
        }
        syncRendererState()
    }

    fun saveCurrentAsPreset() {
        val st = _state.value
        val name = st.aiPresetBadge.ifBlank { "Custom ${st.savedAiPresets.size + 1}" }
        val card = AiPresetCard(
            id = UUID.randomUUID().toString(),
            name = name,
            sliders = st.sliders,
            contrast = st.contrast,
            saturation = st.saturation,
            hdr = st.sdrToHdr,
            critique = st.aiCritique
        )
        val updated = AiStudioClient.savePresetCard(getApplication(), card)
        _state.update { it.copy(savedAiPresets = updated) }
    }

    fun deletePresetCard(id: String) {
        val updated = AiStudioClient.deletePresetCard(getApplication(), id)
        _state.update { it.copy(savedAiPresets = updated) }
    }

    private fun saveAiConfig() {
        val st = _state.value
        AiStudioClient.saveConfig(
            getApplication(),
            AiStudioClient.Config(
                apiKey = st.aiApiKey,
                modelId = st.aiModelId,
                enabled = st.aiEnhancedEnabled,
                prompt = st.aiPrompt
            )
        )
    }

    fun setSdrToHdr(enabled: Boolean) {
        _state.update { cur ->
            val nextPreset = if (enabled && cur.gpu?.supportsHevc10Bit == true) {
                OutputFormatPreset.H265_MAIN10_HW
            } else {
                cur.outputPreset
            }
            cur.copy(sdrToHdr = enabled, outputPreset = nextPreset)
        }
        syncRendererState()
    }

    fun setOutputPreset(preset: OutputFormatPreset) {
        _state.update { it.copy(outputPreset = preset) }
    }

    fun setContainer(container: ContainerFormat) {
        _state.update { it.copy(container = container) }
    }

    fun setBitrateText(text: String) {
        _state.update { it.copy(bitrateText = text.filter { ch -> ch.isDigit() || ch == '.' }) }
    }

    fun setCopyAudio(copy: Boolean) {
        _state.update { it.copy(copyAudio = copy) }
    }

    fun selectEnhanceModel(id: String) {
        _state.update { it.copy(selectedEnhanceModelId = id) }
    }

    fun importOnnxModel(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { ModelVault.importOnnxModel(getApplication(), uri) }
                .onSuccess { entry ->
                    val all = ModelVault.listModels(getApplication())
                    _state.update {
                        it.copy(
                            models = all,
                            selectedEnhanceModelId = if (entry.kind == ModelKind.ENHANCE) entry.id else it.selectedEnhanceModelId
                        )
                    }
                    DiagnosticsExporter.log("vault", "Imported ONNX model: ${entry.name} (${entry.bytes / 1024} KB)")
                }
                .onFailure {
                    DiagnosticsExporter.log("vault", "Import failed: ${it.message}")
                }
        }
    }

    fun deleteModel(entry: ModelCatalogEntry) {
        viewModelScope.launch(Dispatchers.IO) {
            if (ModelVault.deleteModel(entry)) {
                val all = ModelVault.listModels(getApplication())
                _state.update {
                    it.copy(
                        models = all,
                        selectedEnhanceModelId = if (it.selectedEnhanceModelId == entry.id) ModelVault.BUILTIN_GPU_ENHANCER_ID else it.selectedEnhanceModelId
                    )
                }
            }
        }
    }

    fun startEnhancement() {
        val st = _state.value
        val item = st.activeItem ?: return
        if (st.jobProgress.running) return

        cancelFlag.set(false)
        pauseFlag.set(false)

        val selectedModel = st.models.firstOrNull { it.id == st.selectedEnhanceModelId }
        val bitrateMbps = st.bitrateText.toFloatOrNull()
        val ctx = getApplication<Application>()
        EnhancementJobService.update(ctx, "Mexxz Enhancer", "Starting ${item.name}...", 0)

        activeExportJob = viewModelScope.launch(Dispatchers.Default) {
            // If AI Enhanced is enabled with an API key and hasn't mastered this clip yet, run AI Vision Mastering first
            var effectiveSliders = st.sliders
            var effectiveContrast = st.contrast
            var effectiveSaturation = st.saturation
            var effectiveHdr = st.sdrToHdr

            if (st.aiEnhancedEnabled && st.aiApiKey.isNotBlank() && st.aiPresetBadge.isBlank()) {
                _state.update {
                    it.copy(
                        jobProgress = JobProgress(
                            running = true,
                            phase = "AI Studio Mastering",
                            detail = "Tuning via ${st.aiModelId}..."
                        )
                    )
                }
                val aiRes = AiStudioClient.analyzeVideoWithAi(
                    ctx, item.uri, item.durationMs, st.aiApiKey, st.aiModelId, st.aiPrompt,
                    trimStartMs = item.trimStartMs, trimEndMs = item.trimEndMs, multiFrame = true
                )
                if (aiRes.ok) {
                    effectiveSliders = aiRes.sliders
                    effectiveContrast = aiRes.contrast
                    effectiveSaturation = aiRes.saturation
                    effectiveHdr = aiRes.recommendHdr
                    _state.update {
                        it.copy(
                            sliders = aiRes.sliders,
                            contrast = aiRes.contrast,
                            saturation = aiRes.saturation,
                            sdrToHdr = aiRes.recommendHdr,
                            aiCritique = aiRes.critique,
                            aiPresetBadge = aiRes.presetName
                        )
                    }
                    syncRendererState()
                }
            }

            val req = PipelineRequest(
                item = item,
                upscaleTarget = st.upscaleTarget,
                aspectMode = st.aspectMode,
                quality = st.qualityMode,
                interpEnabled = st.interpEnabled,
                interpMultiplier = st.interpMultiplier.factor,
                enhancementsEnabled = st.enhancementsEnabled,
                sliders = effectiveSliders,
                contrast = effectiveContrast,
                saturation = effectiveSaturation,
                sdrToHdr = effectiveHdr,
                outputPreset = st.outputPreset,
                container = st.container,
                bitrateMbps = bitrateMbps,
                copyAudio = st.copyAudio,
                modelPath = selectedModel?.localPath
            )

            val pipeline = VideoPipeline(ctx, cancelFlag, pauseFlag) { prog ->
                _state.update { it.copy(jobProgress = prog) }
                val pct = (prog.fraction * 100f).toInt()
                EnhancementJobService.update(
                    ctx,
                    prog.phase,
                    "${prog.framesDone}/${prog.framesTotal} · ${"%.1f".format(prog.fps)} fps",
                    pct
                )
            }
            val finalProg = pipeline.execute(req)
            _state.update { it.copy(jobProgress = finalProg) }
            EnhancementJobService.stop(ctx)
        }
    }

    fun togglePauseExport() {
        val next = !pauseFlag.get()
        pauseFlag.set(next)
        _state.update { it.copy(jobProgress = it.jobProgress.copy(paused = next)) }
    }

    fun cancelExport() {
        cancelFlag.set(true)
        pauseFlag.set(false)
    }

    fun exportDiagnostics(): File {
        val st = _state.value
        return DiagnosticsExporter.exportZip(getApplication(), st.gpu, st.jobProgress)
    }

    fun checkForUpdates(manual: Boolean = false) {
        val cur = _state.value.updateState
        if (cur.isChecking || cur.isDownloading) return
        _state.update {
            it.copy(
                updateState = cur.copy(
                    isChecking = true,
                    errorMessage = null,
                    statusNote = if (manual) "Checking GitHub releases..." else null
                )
            )
        }
        viewModelScope.launch {
            runCatching { AppUpdater.checkForUpdate() }
                .onSuccess { info ->
                    _state.update { st ->
                        st.copy(
                            updateState = if (info != null) {
                                UpdateDialogState(isChecking = false, updateInfo = info)
                            } else {
                                UpdateDialogState(
                                    isChecking = false,
                                    statusNote = if (manual) "You're on the latest release" else null
                                )
                            }
                        )
                    }
                }
                .onFailure { err ->
                    _state.update { st ->
                        st.copy(
                            updateState = st.updateState.copy(
                                isChecking = false,
                                errorMessage = if (manual) (err.message ?: "Update check failed") else null
                            )
                        )
                    }
                }
        }
    }

    fun startUpdateDownload() {
        val up = _state.value.updateState
        val info = up.updateInfo ?: return
        if (up.isDownloading) return
        val existing = up.downloadedApk
        if (existing != null && existing.exists()) {
            triggerUpdateInstall(existing)
            return
        }

        viewModelScope.launch {
            _state.update {
                it.copy(
                    updateState = it.updateState.copy(
                        isDownloading = true,
                        progress = 0f,
                        bytesStatus = "Starting download...",
                        errorMessage = null
                    )
                )
            }
            runCatching {
                AppUpdater.downloadUpdateApk(getApplication(), info) { frac, done, total ->
                    val mbDone = done / (1024f * 1024f)
                    val mbTotal = if (total > 0L) total / (1024f * 1024f) else 0f
                    val txt = if (mbTotal > 0f) "%.1f / %.1f MB".format(mbDone, mbTotal) else "%.1f MB".format(mbDone)
                    _state.update { st ->
                        st.copy(
                            updateState = st.updateState.copy(progress = frac, bytesStatus = txt)
                        )
                    }
                }
            }.onSuccess { apkFile ->
                _state.update { st ->
                    st.copy(
                        updateState = st.updateState.copy(
                            isDownloading = false,
                            progress = 1f,
                            downloadedApk = apkFile
                        )
                    )
                }
                triggerUpdateInstall(apkFile)
            }.onFailure { err ->
                _state.update { st ->
                    st.copy(
                        updateState = st.updateState.copy(
                            isDownloading = false,
                            errorMessage = err.message ?: "Update download failed"
                        )
                    )
                }
            }
        }
    }

    private fun triggerUpdateInstall(apkFile: File) {
        val ctx = getApplication<Application>()
        if (!AppUpdater.canInstallPackages(ctx)) {
            _state.update {
                it.copy(updateState = it.updateState.copy(needsInstallPermission = true))
            }
            ctx.startActivity(AppUpdater.requestInstallPermissionIntent(ctx))
            return
        }
        _state.update {
            it.copy(updateState = it.updateState.copy(needsInstallPermission = false))
        }
        AppUpdater.launchApkInstaller(ctx, apkFile)
    }

    fun dismissUpdateDialog() {
        _state.update { it.copy(updateState = UpdateDialogState()) }
    }

    private fun syncRendererState(overrideItem: VideoQueueItem? = null) {
        val st = _state.value
        val item = overrideItem ?: st.activeItem
        previewRenderer?.let { r ->
            if (item != null) {
                val crop = FormatPresets.computeCropRect(item.width, item.height, st.aspectMode)
                r.cropScaleX = (crop[2].toFloat() / item.width.coerceAtLeast(1).toFloat()).coerceIn(0.2f, 1f)
                r.cropScaleY = (crop[3].toFloat() / item.height.coerceAtLeast(1).toFloat()).coerceIn(0.2f, 1f)
                r.videoAspect = crop[2].toFloat() / crop[3].coerceAtLeast(1).toFloat()
            }
            r.compareMode = st.compareMode
            r.splitPos = st.splitPosition
            r.enhancementsEnabled = st.enhancementsEnabled
            r.sliders = st.sliders
            r.contrast = st.contrast
            r.saturation = st.saturation
            r.hdrPreview = st.sdrToHdr
        }
        requestGlRender?.invoke()
    }

    private fun probeVideoUri(ctx: Application, uri: Uri): VideoQueueItem {
        var name = "video.mp4"
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) name = c.getString(idx) ?: name
            }
        }

        val retriever = MediaMetadataRetriever()
        retriever.setDataSource(ctx, uri)
        val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 1280
        val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 720
        val rotation = ((retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0) % 360 + 360) % 360
        val codedW = FormatPresets.even(rawW)
        val codedH = FormatPresets.even(rawH)
        val swapSides = rotation == 90 || rotation == 270
        val dispW = if (swapSides) codedH else codedW
        val dispH = if (swapSides) codedW else codedH
        val dur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 1000L
        val hasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) != null

        var fps = 30f
        var mime = "video/avc"
        val waveform = FloatArray(40) { if (hasAudio) 0.18f else 0f }
        val extractor = MediaExtractor()
        runCatching {
            extractor.setDataSource(ctx, uri, null)
            var audioTrackIdx = -1
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val m = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (m.startsWith("video/")) {
                    mime = m
                    if (fmt.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                        fps = fmt.getInteger(MediaFormat.KEY_FRAME_RATE).toFloat().coerceAtLeast(1f)
                    }
                } else if (m.startsWith("audio/") && audioTrackIdx < 0) {
                    audioTrackIdx = i
                }
            }
            if (audioTrackIdx >= 0 && dur > 0L) {
                extractor.selectTrack(audioTrackIdx)
                val stepUs = (dur.coerceAtLeast(400L) * 1000L) / waveform.size
                var maxSz = 1L
                val rawSizes = LongArray(waveform.size)
                for (b in waveform.indices) {
                    extractor.seekTo(b * stepUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                    var sum = 0L
                    repeat(3) {
                        val sz = extractor.sampleSize
                        if (sz > 0) sum += sz
                        extractor.advance()
                    }
                    rawSizes[b] = sum
                    if (sum > maxSz) maxSz = sum
                }
                for (b in waveform.indices) {
                    waveform[b] = (0.14f + 0.86f * (rawSizes[b].toFloat() / maxSz.toFloat())).coerceIn(0.10f, 1.0f)
                }
            }
        }
        runCatching { extractor.release() }

        val decodedMap = HashMap<String, ImageBitmap>(10)
        val thumbFile = File(ctx.cacheDir, "thumb_${UUID.randomUUID()}.jpg")
        runCatching {
            val bmp = retriever.getFrameAtTime((dur * 200L), MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            if (bmp != null) {
                val tw = 160
                val th = ((bmp.height.toFloat() / bmp.width.coerceAtLeast(1)) * tw).toInt().coerceIn(48, 220)
                val scaled = Bitmap.createScaledBitmap(bmp, tw, th, true)
                bmp.recycle()
                FileOutputStream(thumbFile).use { fos ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 82, fos)
                }
                decodedMap[thumbFile.absolutePath] = scaled.asImageBitmap()
            }
        }

        val itemId = UUID.randomUUID().toString()
        val strip = mutableListOf<String>()
        runCatching {
            val count = 8
            for (k in 0 until count) {
                val tUs = ((dur.coerceAtLeast(500L) * 1000L) * k) / count
                val raw = retriever.getFrameAtTime(tUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: continue
                val sw = 112
                val sh = ((raw.height.toFloat() / raw.width.coerceAtLeast(1)) * sw).toInt().coerceIn(32, 160)
                val small = Bitmap.createScaledBitmap(raw, sw, sh, true)
                raw.recycle()
                val f = File(ctx.cacheDir, "strip_${itemId}_$k.jpg")
                FileOutputStream(f).use { fos -> small.compress(Bitmap.CompressFormat.JPEG, 70, fos) }
                decodedMap[f.absolutePath] = small.asImageBitmap()
                strip += f.absolutePath
            }
        }
        runCatching { retriever.release() }
        if (decodedMap.isNotEmpty()) {
            _thumbBitmaps.update { it + decodedMap }
        }

        return VideoQueueItem(
            id = itemId,
            uri = uri,
            name = name,
            width = dispW,
            height = dispH,
            codedWidth = codedW,
            codedHeight = codedH,
            rotationDegrees = rotation,
            fps = fps,
            durationMs = dur,
            trimStartMs = 0L,
            trimEndMs = dur,
            hasAudio = hasAudio,
            mimeType = mime,
            thumbnailPath = if (thumbFile.exists()) thumbFile.absolutePath else null,
            timelineThumbs = strip,
            waveformPeaks = waveform.toList()
        )
    }

    override fun onCleared() {
        super.onCleared()
        cancelFlag.set(true)
        activeExportJob?.cancel()
        previewRenderer?.release()
        player.release()
    }
}
