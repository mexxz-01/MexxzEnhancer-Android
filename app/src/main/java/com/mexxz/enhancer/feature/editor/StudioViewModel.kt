package com.mexxz.enhancer.feature.editor

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.opengl.GLSurfaceView
import android.provider.OpenableColumns
import androidx.annotation.OptIn
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import com.mexxz.enhancer.ai.AiStudioClient
import com.mexxz.enhancer.app.AppUpdater
import com.mexxz.enhancer.app.DiagnosticsExporter
import com.mexxz.enhancer.app.FormatPresets
import com.mexxz.enhancer.app.GpuCapabilityProbe
import com.mexxz.enhancer.core.billing.BillingManager
import com.mexxz.enhancer.core.billing.BillingProductOffer
import com.mexxz.enhancer.core.billing.EntitlementRepository
import com.mexxz.enhancer.core.billing.EntitlementState
import com.mexxz.enhancer.core.billing.SubscriptionPlanId
import com.mexxz.enhancer.core.data.DraftDao
import com.mexxz.enhancer.core.data.DraftEntity
import com.mexxz.enhancer.core.data.PreferencesRepository
import com.mexxz.enhancer.core.data.UndoRedoManager
import com.mexxz.enhancer.core.data.UserPreferences
import com.mexxz.enhancer.core.gl.PhotoGlProcessor
import com.mexxz.enhancer.core.gl.PhotoPreviewRenderer
import com.mexxz.enhancer.core.gl.ShaderUniformSnapshot
import com.mexxz.enhancer.core.media.OnDeviceAiProcessor
import com.mexxz.enhancer.core.media.VideoMedia3Engine
import com.mexxz.enhancer.core.model.ActiveMediaItem
import com.mexxz.enhancer.core.model.AdjustmentParams
import com.mexxz.enhancer.core.model.AiSmartParams
import com.mexxz.enhancer.core.model.AudioParams
import com.mexxz.enhancer.core.model.LutFilterParams
import com.mexxz.enhancer.core.model.OverlayParams
import com.mexxz.enhancer.core.model.StudioEditState
import com.mexxz.enhancer.core.model.StudioExportConfig
import com.mexxz.enhancer.core.model.StudioExportProgress
import com.mexxz.enhancer.core.model.StudioMediaKind
import com.mexxz.enhancer.core.model.VfxParams
import com.mexxz.enhancer.core.network.BundleDownloadState
import com.mexxz.enhancer.core.network.EffectCatalogRepository
import com.mexxz.enhancer.core.network.RemoteEffectDto
import com.mexxz.enhancer.engine.NativeBridge
import com.mexxz.enhancer.model.CompareMode
import com.mexxz.enhancer.model.GpuCapabilities
import com.mexxz.enhancer.model.UpdateDialogState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import javax.inject.Inject

@Serializable
private data class PersistedDraftPayload(
    val intensity: Float = 0.85f,
    val sharpness: Float = 0.35f,
    val denoise: Float = 0.20f,
    val contrast: Float = 1.04f,
    val saturation: Float = 1.06f,
    val warmth: Float = 0.0f,
    val lutId: String = "none",
    val lutIntensity: Float = 0.85f
)

@OptIn(UnstableApi::class)
@HiltViewModel
class StudioViewModel @Inject constructor(
    private val app: Application,
    private val draftDao: DraftDao,
    private val prefsRepo: PreferencesRepository,
    private val catalogRepo: EffectCatalogRepository,
    private val billingManager: BillingManager,
    private val entitlementRepo: EntitlementRepository,
    private val json: Json
) : AndroidViewModel(app) {

    private val undoRedo = UndoRedoManager(StudioEditState())

    private val _editState = MutableStateFlow(StudioEditState())
    val editState: StateFlow<StudioEditState> = _editState.asStateFlow()

    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    private val _activeMedia = MutableStateFlow<ActiveMediaItem?>(null)
    val activeMedia: StateFlow<ActiveMediaItem?> = _activeMedia.asStateFlow()

    private val _exportConfig = MutableStateFlow(StudioExportConfig())
    val exportConfig: StateFlow<StudioExportConfig> = _exportConfig.asStateFlow()

    private val _photoExportProgress = MutableStateFlow(StudioExportProgress())

    private val _compareMode = MutableStateFlow(CompareMode.SPLIT)
    val compareMode: StateFlow<CompareMode> = _compareMode.asStateFlow()

    private val _splitPos = MutableStateFlow(0.5f)
    val splitPos: StateFlow<Float> = _splitPos.asStateFlow()

    private val _holdOriginal = MutableStateFlow(false)
    val holdOriginal: StateFlow<Boolean> = _holdOriginal.asStateFlow()

    private val _playbackPosMs = MutableStateFlow(0L)
    val playbackPosMs: StateFlow<Long> = _playbackPosMs.asStateFlow()

    private val _playbackDurMs = MutableStateFlow(0L)
    val playbackDurMs: StateFlow<Long> = _playbackDurMs.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _gpuCaps = MutableStateFlow<GpuCapabilities?>(null)
    val gpuCaps: StateFlow<GpuCapabilities?> = _gpuCaps.asStateFlow()

    private val _updateState = MutableStateFlow(UpdateDialogState())
    val updateState: StateFlow<UpdateDialogState> = _updateState.asStateFlow()

    private val _cacheSizeBytes = MutableStateFlow(0L)
    val cacheSizeBytes: StateFlow<Long> = _cacheSizeBytes.asStateFlow()

    // AI Studio (Gemini) state
    private val _aiApiKey = MutableStateFlow("")
    val aiApiKey: StateFlow<String> = _aiApiKey.asStateFlow()

    private val _aiModelId = MutableStateFlow("gemini-3.5-flash-lite")
    val aiModelId: StateFlow<String> = _aiModelId.asStateFlow()

    private val _availableAiModels = MutableStateFlow(AiStudioClient.AVAILABLE_MODELS)
    val availableAiModels: StateFlow<List<String>> = _availableAiModels.asStateFlow()

    private val _aiPrompt = MutableStateFlow("Cinema crisp mastering: remove noise/compression, natural tone")
    val aiPrompt: StateFlow<String> = _aiPrompt.asStateFlow()

    private val _aiStatus = MutableStateFlow("")
    val aiStatus: StateFlow<String> = _aiStatus.asStateFlow()

    private val _isAiBusy = MutableStateFlow(false)
    val isAiBusy: StateFlow<Boolean> = _isAiBusy.asStateFlow()

    val drafts: StateFlow<List<DraftEntity>> = draftDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val prefs: StateFlow<UserPreferences> = prefsRepo.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val entitlement: StateFlow<EntitlementState> = entitlementRepo.entitlement
    val billingOffers: StateFlow<List<BillingProductOffer>> = billingManager.offers
    val effectsCatalog: StateFlow<List<RemoteEffectDto>> = catalogRepo.catalog
    val downloadStates: StateFlow<Map<String, BundleDownloadState>> = catalogRepo.downloadStates

    // Live GPU Shader snapshot read on GL threads (Media3 ExoPlayer, Transformer, Photo Preview, Photo Export)
    @Volatile
    private var currentLutBmp: Bitmap? = null
    @Volatile
    private var currentLutVer: Long = 0L
    @Volatile
    private var currentMaskBmp: Bitmap? = null
    @Volatile
    private var currentMaskVer: Long = 0L
    @Volatile
    private var currentOverlayBmp: Bitmap? = null
    @Volatile
    private var currentOverlayVer: Long = 0L

    @Volatile
    private var photoSourceBmp: Bitmap? = null
    @Volatile
    private var photoPreviewRenderer: PhotoPreviewRenderer? = null
    private var requestPhotoGlRender: (() -> Unit)? = null

    val snapshotProvider: () -> ShaderUniformSnapshot = {
        val st = _editState.value
        ShaderUniformSnapshot(
            adjustments = st.adjustments,
            lut = st.lut,
            vfx = st.vfx,
            ai = st.ai,
            overlay = st.overlay,
            lutBitmap = currentLutBmp,
            lutVersion = currentLutVer,
            maskBitmap = currentMaskBmp,
            maskVersion = currentMaskVer,
            overlayBitmap = currentOverlayBmp,
            overlayVersion = currentOverlayVer,
            compareMode = _compareMode.value,
            splitPos = _splitPos.value,
            bypassToOriginal = _holdOriginal.value
        )
    }

    val videoEngine: VideoMedia3Engine = VideoMedia3Engine(app, snapshotProvider)

    val videoExportProgress: StateFlow<StudioExportProgress> = videoEngine.exportProgress
    val photoExportProgress: StateFlow<StudioExportProgress> = _photoExportProgress.asStateFlow()

    init {
        val aiCfg = AiStudioClient.loadConfig(app)
        _aiApiKey.value = aiCfg.apiKey
        _aiModelId.value = aiCfg.modelId
        _aiPrompt.value = aiCfg.prompt
        _aiStatus.value = if (aiCfg.hasKey) "Key ready (${aiCfg.modelId})" else ""

        billingManager.connectAndQuery()
        checkForUpdates(manual = false)

        videoEngine.player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _isPlaying.value = isPlaying
            }
        })

        viewModelScope.launch(Dispatchers.IO) {
            _gpuCaps.value = GpuCapabilityProbe.probe(app)
            catalogRepo.loadCatalog(prefs.value.remoteCatalogUrl)
            _cacheSizeBytes.value = catalogRepo.cacheSizeBytes()
        }

        viewModelScope.launch {
            while (true) {
                val p = videoEngine.player
                if (p.playbackState != Player.STATE_IDLE && p.isPlaying) {
                    val pos = p.currentPosition.coerceAtLeast(0L)
                    val dur = p.duration.coerceAtLeast(_activeMedia.value?.durationMs ?: 0L)
                    _playbackPosMs.value = pos
                    _playbackDurMs.value = dur
                }
                delay(80L)
            }
        }
    }

    fun attachPhotoGlView(glSurfaceView: GLSurfaceView): PhotoPreviewRenderer {
        val renderer = PhotoPreviewRenderer(snapshotProvider).apply {
            photoSourceBmp?.let { bmp ->
                photoBitmap = bmp
                photoVersion = System.nanoTime()
            }
        }
        photoPreviewRenderer = renderer
        requestPhotoGlRender = { glSurfaceView.requestRender() }
        return renderer
    }

    fun importMedia(uri: Uri, onReady: () -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                app.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val mime = app.contentResolver.getType(uri).orEmpty()
            val isPhoto = mime.startsWith("image/")
            val item = if (isPhoto) probePhotoUri(uri, mime) else probeVideoUri(uri, mime)
            if (item != null) {
                withContext(Dispatchers.Main) {
                    loadActiveItem(item, StudioEditState(trimStartMs = 0L, trimEndMs = item.durationMs))
                    onReady()
                }
                saveDraft()
            }
        }
    }

    fun openDraft(draft: DraftEntity, onReady: () -> Unit = {}) {
        val uri = runCatching { Uri.parse(draft.uriString) }.getOrNull() ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val item = if (draft.mediaType == StudioMediaKind.PHOTO.name) {
                probePhotoUri(uri, "image/jpeg")
            } else {
                probeVideoUri(uri, "video/mp4")
            } ?: return@launch

            val p = runCatching { json.decodeFromString<PersistedDraftPayload>(draft.stateJson) }
                .getOrDefault(PersistedDraftPayload())
            val restored = StudioEditState(
                adjustments = AdjustmentParams(
                    intensity = p.intensity,
                    sharpness = p.sharpness,
                    denoise = p.denoise,
                    contrast = p.contrast,
                    saturation = p.saturation,
                    warmth = p.warmth
                ),
                lut = LutFilterParams(selectedId = p.lutId, intensity = p.lutIntensity),
                trimStartMs = draft.trimStartMs,
                trimEndMs = draft.trimEndMs
            )
            withContext(Dispatchers.Main) {
                loadActiveItem(item, restored)
                onReady()
            }
            if (p.lutId != "none") {
                selectLut(p.lutId, p.lutIntensity, pushUndo = false)
            }
        }
    }

    fun deleteDraft(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            draftDao.deleteById(id)
        }
    }

    fun saveDraft() {
        val item = _activeMedia.value ?: return
        val st = _editState.value
        viewModelScope.launch(Dispatchers.IO) {
            val payload = json.encodeToString(
                PersistedDraftPayload(
                    intensity = st.adjustments.intensity,
                    sharpness = st.adjustments.sharpness,
                    denoise = st.adjustments.denoise,
                    contrast = st.adjustments.contrast,
                    saturation = st.adjustments.saturation,
                    warmth = st.adjustments.warmth,
                    lutId = st.lut.selectedId,
                    lutIntensity = st.lut.intensity
                )
            )
            draftDao.upsert(
                DraftEntity(
                    id = item.id,
                    title = item.name,
                    uriString = item.uri.toString(),
                    mediaType = item.kind.name,
                    width = item.width,
                    height = item.height,
                    fps = item.fps,
                    durationMs = item.durationMs,
                    trimStartMs = st.trimStartMs,
                    trimEndMs = st.trimEndMs,
                    thumbnailPath = item.thumbPath,
                    stateJson = payload,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
        }
    }

    private fun loadActiveItem(item: ActiveMediaItem, initialEdit: StudioEditState) {
        _activeMedia.value = item
        undoRedo.reset(initialEdit)
        _editState.value = initialEdit
        _canUndo.value = false
        _canRedo.value = false
        currentMaskBmp = null
        currentMaskVer = 0L

        if (item.kind == StudioMediaKind.VIDEO) {
            _playbackPosMs.value = 0L
            _playbackDurMs.value = item.durationMs.coerceAtLeast(1L)
            videoEngine.loadVideo(item)
            videoEngine.updateAudioParams(initialEdit.audio)
        } else {
            videoEngine.player.pause()
            viewModelScope.launch(Dispatchers.IO) {
                val bmp = PhotoGlProcessor.decodeOrientedBitmap(app, item.uri, maxLongSide = 2048)
                photoSourceBmp = bmp
                photoPreviewRenderer?.apply {
                    photoBitmap = bmp
                    photoVersion = System.nanoTime()
                }
                requestPhotoGlRender?.invoke()
            }
        }
    }

    fun updateEdit(pushUndo: Boolean = true, transform: (StudioEditState) -> StudioEditState) {
        val next = transform(_editState.value)
        if (next == _editState.value) return
        if (pushUndo) {
            undoRedo.push(next)
            _canUndo.value = undoRedo.canUndo
            _canRedo.value = undoRedo.canRedo
        }
        _editState.value = next
        videoEngine.updateAudioParams(next.audio)
        triggerGlRedraw()
    }

    fun undo() {
        val prev = undoRedo.undo() ?: return
        _editState.value = prev
        _canUndo.value = undoRedo.canUndo
        _canRedo.value = undoRedo.canRedo
        videoEngine.updateAudioParams(prev.audio)
        triggerGlRedraw()
    }

    fun redo() {
        val next = undoRedo.redo() ?: return
        _editState.value = next
        _canUndo.value = undoRedo.canUndo
        _canRedo.value = undoRedo.canRedo
        videoEngine.updateAudioParams(next.audio)
        triggerGlRedraw()
    }

    fun applyAutoEnhance() {
        updateEdit { it.copy(adjustments = AdjustmentParams.AUTO_ENHANCE) }
    }

    fun resetAdjustments() {
        updateEdit { it.copy(adjustments = AdjustmentParams.DEFAULT) }
    }

    fun selectLut(effectId: String, intensity: Float = _editState.value.lut.intensity, pushUndo: Boolean = true) {
        if (effectId == "none") {
            currentLutBmp = null
            currentLutVer++
            updateEdit(pushUndo) { it.copy(lut = LutFilterParams("none", "Original", intensity)) }
            return
        }
        val item = effectsCatalog.value.firstOrNull { it.id == effectId } ?: return
        viewModelScope.launch(Dispatchers.IO) {
            if (catalogRepo.loadLutBitmap(item) == null && item.downloadUrl.isNotBlank()) {
                catalogRepo.downloadEffectBundle(item, prefs.value.cacheLimitMb * 1024L * 1024L)
                _cacheSizeBytes.value = catalogRepo.cacheSizeBytes()
            }
            val bmp = catalogRepo.loadLutBitmap(item)
            if (bmp != null) {
                currentLutBmp = bmp
                currentLutVer++
                withContext(Dispatchers.Main) {
                    updateEdit(pushUndo) { it.copy(lut = LutFilterParams(item.id, item.name, intensity)) }
                }
            }
        }
    }

    fun toggleWatermark(enabled: Boolean, text: String = _editState.value.overlay.watermarkText) {
        if (enabled) {
            viewModelScope.launch(Dispatchers.IO) {
                currentOverlayBmp = OnDeviceAiProcessor.renderWatermarkBitmap(text)
                currentOverlayVer++
                withContext(Dispatchers.Main) {
                    updateEdit { it.copy(overlay = it.overlay.copy(watermarkEnabled = true, watermarkText = text)) }
                }
            }
        } else {
            updateEdit { it.copy(overlay = it.overlay.copy(watermarkEnabled = false, watermarkText = text)) }
        }
    }

    fun generatePortraitMaskAndApply(portraitBlur: Float, faceRetouch: Float, eyeClarity: Float) {
        val item = _activeMedia.value ?: return
        updateEdit {
            it.copy(
                ai = it.ai.copy(
                    portraitBlur = portraitBlur,
                    faceRetouch = faceRetouch,
                    eyeTeethClarity = eyeClarity
                )
            )
        }
        if (currentMaskBmp != null) return

        viewModelScope.launch(Dispatchers.IO) {
            val sampleBmp = if (item.kind == StudioMediaKind.PHOTO) {
                photoSourceBmp ?: PhotoGlProcessor.decodeOrientedBitmap(app, item.uri, 1024)
            } else {
                extractFrameBitmap(item.uri, _playbackPosMs.value * 1000L)
            } ?: return@launch

            val mask = OnDeviceAiProcessor.generatePortraitAndFaceMask(sampleBmp)
            if (mask != null) {
                currentMaskBmp = mask
                currentMaskVer++
                withContext(Dispatchers.Main) { triggerGlRedraw() }
            }
        }
    }

    fun setAiKey(key: String) {
        _aiApiKey.value = key
        saveAiPrefs()
    }

    fun setAiModel(modelId: String) {
        _aiModelId.value = modelId
        saveAiPrefs()
    }

    fun setAiPrompt(prompt: String) {
        _aiPrompt.value = prompt
        saveAiPrefs()
    }

    fun verifyAndMasterWithGemini() {
        val item = _activeMedia.value ?: return
        if (_isAiBusy.value) return
        _isAiBusy.value = true
        _aiStatus.value = "Verifying & scanning with ${_aiModelId.value}..."
        saveAiPrefs()

        viewModelScope.launch(Dispatchers.IO) {
            val vRes = AiStudioClient.verifyKeyAndDiscover(_aiApiKey.value, _aiModelId.value)
            _availableAiModels.value = vRes.models
            if (!vRes.ok) {
                _aiStatus.value = vRes.message
                _isAiBusy.value = false
                return@launch
            }
            _aiModelId.value = vRes.activeModelId
            saveAiPrefs()

            val res = AiStudioClient.analyzeVideoWithAi(
                context = app,
                uri = item.uri,
                durationMs = item.durationMs.coerceAtLeast(1000L),
                apiKey = _aiApiKey.value,
                modelId = vRes.activeModelId,
                userPrompt = _aiPrompt.value,
                multiFrame = (item.kind == StudioMediaKind.VIDEO)
            )
            _isAiBusy.value = false
            if (res.ok) {
                _aiStatus.value = res.critique
                withContext(Dispatchers.Main) {
                    updateEdit { cur ->
                        cur.copy(
                            adjustments = cur.adjustments.copy(
                                intensity = 1f,
                                sharpness = (res.sliders.sharpen + res.sliders.deblur) / 200f,
                                denoise = res.sliders.reduceNoise / 100f,
                                contrast = res.contrast,
                                saturation = res.saturation,
                                hdrToneMap = res.recommendHdr
                            ),
                            ai = cur.ai.copy(
                                geminiAiActive = true,
                                geminiCritique = res.critique,
                                geminiPresetName = res.presetName
                            )
                        )
                    }
                }
            } else {
                _aiStatus.value = res.error ?: "AI scan failed"
            }
        }
    }

    private fun saveAiPrefs() {
        AiStudioClient.saveConfig(
            app,
            AiStudioClient.Config(
                apiKey = _aiApiKey.value,
                modelId = _aiModelId.value,
                enabled = _editState.value.ai.geminiAiActive,
                prompt = _aiPrompt.value
            )
        )
    }

    fun setCompareMode(mode: CompareMode) {
        _compareMode.value = mode
        triggerGlRedraw()
    }

    fun setSplitPos(pos: Float) {
        _splitPos.value = pos.coerceIn(0f, 1f)
        triggerGlRedraw()
    }

    fun setHoldOriginal(hold: Boolean) {
        _holdOriginal.value = hold
        triggerGlRedraw()
    }

    fun togglePlayPause() {
        val p = videoEngine.player
        if (p.isPlaying) p.pause() else p.play()
    }

    fun seekTo(ms: Long) {
        val dur = _activeMedia.value?.durationMs?.coerceAtLeast(1L) ?: 1L
        val bounded = ms.coerceIn(0L, dur)
        _playbackPosMs.value = bounded
        videoEngine.player.seekTo(bounded)
    }

    fun updateExportConfig(transform: (StudioExportConfig) -> StudioExportConfig) {
        _exportConfig.value = transform(_exportConfig.value)
    }

    fun startExport() {
        val item = _activeMedia.value ?: return
        val cfg = _exportConfig.value
        val st = _editState.value
        saveDraft()

        if (item.kind == StudioMediaKind.VIDEO) {
            videoEngine.startMp4Export(
                item = item,
                exportCfg = cfg,
                aspectMode = st.aspectMode,
                trimStartMs = st.trimStartMs,
                trimEndMs = st.trimEndMs
            )
        } else {
            exportPhoto(item, cfg, st)
        }
    }

    private fun exportPhoto(item: ActiveMediaItem, cfg: StudioExportConfig, st: StudioEditState) {
        viewModelScope.launch(Dispatchers.IO) {
            _photoExportProgress.value = StudioExportProgress(running = true, progress = 0.25f, phase = "Decoding full-res photo...")
            val full = PhotoGlProcessor.decodeOrientedBitmap(app, item.uri, maxLongSide = 4096)
            if (full == null) {
                _photoExportProgress.value = StudioExportProgress(running = false, error = "Cannot decode photo")
                return@launch
            }
            var working = full
            if (st.ai.superRes2x) {
                _photoExportProgress.value = StudioExportProgress(running = true, progress = 0.45f, phase = "2× Super-Resolution upscale...")
                working = upscaleBitmap2xNative(full)
                if (working !== full) full.recycle()
            }
            _photoExportProgress.value = StudioExportProgress(running = true, progress = 0.72f, phase = "Rendering OpenGL ES 3.0 shaders...")
            val rendered = PhotoGlProcessor.renderOffscreen(working, snapshotProvider())
            if (working !== rendered) working.recycle()

            val savedUri = PhotoGlProcessor.exportPhotoToGallery(
                context = app,
                rendered = rendered,
                origName = item.name,
                format = cfg.photoFormat,
                quality = cfg.photoQuality
            )
            rendered.recycle()

            _photoExportProgress.value = if (savedUri != null) {
                StudioExportProgress(
                    running = false,
                    progress = 1f,
                    phase = "Photo Saved",
                    outputUri = savedUri,
                    outputPath = "Pictures/MexxzEnhancer"
                )
            } else {
                StudioExportProgress(running = false, error = "Failed writing photo to Gallery")
            }
        }
    }

    private fun upscaleBitmap2xNative(src: Bitmap): Bitmap {
        val sw = src.width.coerceAtLeast(2)
        val sh = src.height.coerceAtLeast(2)
        val dw = (sw * 2).coerceAtMost(4096)
        val dh = (sh * 2).coerceAtMost(4096)
        val inBuf = ByteBuffer.allocateDirect(sw * sh * 4).order(ByteOrder.nativeOrder())
        src.copyPixelsToBuffer(inBuf)
        inBuf.position(0)
        val outBuf = ByteBuffer.allocateDirect(dw * dh * 4).order(ByteOrder.nativeOrder())
        NativeBridge.bicubicResizeRgba(inBuf, sw, sh, outBuf, dw, dh)
        outBuf.position(0)
        val outBmp = Bitmap.createBitmap(dw, dh, Bitmap.Config.ARGB_8888)
        outBmp.copyPixelsFromBuffer(outBuf)
        return outBmp
    }

    fun cancelExport() {
        videoEngine.cancelExport()
        _photoExportProgress.value = StudioExportProgress()
    }

    fun clearExportStatus() {
        videoEngine.resetExportState()
        _photoExportProgress.value = StudioExportProgress()
    }

    fun launchPurchase(activity: Activity, plan: SubscriptionPlanId) {
        billingManager.launchPurchase(activity, plan)
    }

    fun restorePurchases() {
        billingManager.restorePurchases(silent = false)
    }

    fun updateExportDefaults(res: String, fps: Int, tier: String, codec: String) {
        viewModelScope.launch { prefsRepo.updateExportDefaults(res, fps, tier, codec) }
    }

    fun setCacheLimitMb(mb: Long) {
        viewModelScope.launch { prefsRepo.setCacheLimitMb(mb) }
    }

    fun clearEffectCache() {
        viewModelScope.launch(Dispatchers.IO) {
            _cacheSizeBytes.value = catalogRepo.clearDownloadedCache()
        }
    }

    fun refreshRemoteCatalog(url: String = prefs.value.remoteCatalogUrl) {
        viewModelScope.launch(Dispatchers.IO) {
            catalogRepo.loadCatalog(url)
            _cacheSizeBytes.value = catalogRepo.cacheSizeBytes()
        }
    }

    fun checkForUpdates(manual: Boolean = false) {
        if (_updateState.value.isChecking || _updateState.value.isDownloading) return
        _updateState.update { it.copy(isChecking = true, errorMessage = null, statusNote = if (manual) "Checking GitHub..." else null) }
        viewModelScope.launch {
            runCatching { AppUpdater.checkForUpdate() }
                .onSuccess { info ->
                    _updateState.value = if (info != null) {
                        UpdateDialogState(isChecking = false, updateInfo = info)
                    } else {
                        UpdateDialogState(isChecking = false, statusNote = if (manual) "Latest version installed" else null)
                    }
                }
                .onFailure { err ->
                    _updateState.update { it.copy(isChecking = false, errorMessage = if (manual) err.message else null) }
                }
        }
    }

    fun startUpdateDownload() {
        val info = _updateState.value.updateInfo ?: return
        val existing = _updateState.value.downloadedApk
        if (existing != null && existing.exists()) {
            triggerInstall(existing)
            return
        }
        viewModelScope.launch {
            _updateState.update { it.copy(isDownloading = true, progress = 0f, bytesStatus = "Starting...") }
            runCatching {
                AppUpdater.downloadUpdateApk(app, info) { f, done, total ->
                    val mbDone = done / (1024f * 1024f)
                    val mbTotal = if (total > 0L) total / (1024f * 1024f) else 0f
                    _updateState.update {
                        it.copy(
                            progress = f,
                            bytesStatus = if (mbTotal > 0f) "%.1f/%.1f MB".format(mbDone, mbTotal) else "%.1f MB".format(mbDone)
                        )
                    }
                }
            }.onSuccess { apk ->
                _updateState.update { it.copy(isDownloading = false, progress = 1f, downloadedApk = apk) }
                triggerInstall(apk)
            }.onFailure { err ->
                _updateState.update { it.copy(isDownloading = false, errorMessage = err.message) }
            }
        }
    }

    private fun triggerInstall(apk: File) {
        if (!AppUpdater.canInstallPackages(app)) {
            _updateState.update { it.copy(needsInstallPermission = true) }
            app.startActivity(AppUpdater.requestInstallPermissionIntent(app))
            return
        }
        AppUpdater.launchApkInstaller(app, apk)
    }

    fun dismissUpdateDialog() {
        _updateState.value = UpdateDialogState()
    }

    fun exportDiagnostics(): File =
        DiagnosticsExporter.exportZip(app, _gpuCaps.value, null)

    private fun triggerGlRedraw() {
        if (_activeMedia.value?.kind == StudioMediaKind.PHOTO) {
            requestPhotoGlRender?.invoke()
        } else {
            videoEngine.notifyUniformsChanged()
        }
    }

    private fun extractFrameBitmap(uri: Uri, timeUs: Long): Bitmap? {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(app, uri)
            r.getFrameAtTime(timeUs.coerceAtLeast(0L), MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { r.release() }
        }
    }

    private fun queryDisplayName(uri: Uri, fallback: String): String {
        var name = fallback
        app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (i >= 0) name = c.getString(i) ?: fallback
            }
        }
        return name
    }

    private fun probePhotoUri(uri: Uri, mime: String): ActiveMediaItem? {
        val name = queryDisplayName(uri, "photo.jpg")
        val bmp = PhotoGlProcessor.decodeOrientedBitmap(app, uri, 2048) ?: return null
        val itemId = UUID.randomUUID().toString()
        val thumbFile = File(app.cacheDir, "pthumb_$itemId.jpg")
        val tw = 160
        val th = ((bmp.height.toFloat() / bmp.width.coerceAtLeast(1)) * tw).toInt().coerceIn(64, 240)
        val thumb = Bitmap.createScaledBitmap(bmp, tw, th, true)
        FileOutputStream(thumbFile).use { thumb.compress(Bitmap.CompressFormat.JPEG, 78, it) }
        thumb.recycle()
        val w = bmp.width
        val h = bmp.height
        bmp.recycle()
        return ActiveMediaItem(
            id = itemId,
            uri = uri,
            name = name,
            kind = StudioMediaKind.PHOTO,
            width = FormatPresets.even(w),
            height = FormatPresets.even(h),
            mimeType = mime.ifBlank { "image/jpeg" },
            thumbPath = thumbFile.absolutePath
        )
    }

    private fun probeVideoUri(uri: Uri, mimeHint: String): ActiveMediaItem? {
        val name = queryDisplayName(uri, "video.mp4")
        val retriever = MediaMetadataRetriever()
        retriever.setDataSource(app, uri)
        val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 1280
        val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 720
        val rot = ((retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0) % 360 + 360) % 360
        val dur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 1000L

        val swap = rot == 90 || rot == 270
        val dispW = FormatPresets.even(if (swap) rawH else rawW)
        val dispH = FormatPresets.even(if (swap) rawW else rawH)

        var fps = 30f
        var mime = mimeHint.ifBlank { "video/mp4" }
        val extractor = MediaExtractor()
        runCatching {
            extractor.setDataSource(app, uri, null)
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val m = f.getString(MediaFormat.KEY_MIME) ?: continue
                if (m.startsWith("video/")) {
                    mime = m
                    if (f.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                        fps = f.getInteger(MediaFormat.KEY_FRAME_RATE).toFloat().coerceAtLeast(1f)
                    }
                    break
                }
            }
        }
        runCatching { extractor.release() }

        val itemId = UUID.randomUUID().toString()
        val thumbFile = File(app.cacheDir, "vthumb_$itemId.jpg")
        runCatching {
            val bmp = retriever.getFrameAtTime(dur * 250L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            if (bmp != null) {
                val tw = 160
                val th = ((bmp.height.toFloat() / bmp.width.coerceAtLeast(1)) * tw).toInt().coerceIn(64, 240)
                val small = Bitmap.createScaledBitmap(bmp, tw, th, true)
                bmp.recycle()
                FileOutputStream(thumbFile).use { small.compress(Bitmap.CompressFormat.JPEG, 78, it) }
                small.recycle()
            }
        }
        runCatching { retriever.release() }

        return ActiveMediaItem(
            id = itemId,
            uri = uri,
            name = name,
            kind = StudioMediaKind.VIDEO,
            width = dispW,
            height = dispH,
            rotation = rot,
            fps = fps,
            durationMs = dur,
            mimeType = mime,
            thumbPath = if (thumbFile.exists()) thumbFile.absolutePath else null
        )
    }

    override fun onCleared() {
        super.onCleared()
        videoEngine.release()
        photoPreviewRenderer?.release()
    }
}
