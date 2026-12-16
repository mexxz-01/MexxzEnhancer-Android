package com.mexxz.enhancer.ui

import android.content.Intent
import android.opengl.GLSurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Hd
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.mexxz.enhancer.BuildConfig
import com.mexxz.enhancer.app.FormatPresets
import com.mexxz.enhancer.engine.PreviewGlRenderer
import com.mexxz.enhancer.model.AppScreen
import com.mexxz.enhancer.model.CompareMode
import com.mexxz.enhancer.model.ContainerFormat
import com.mexxz.enhancer.model.EnhancementSliders
import com.mexxz.enhancer.model.InterpMultiplier
import com.mexxz.enhancer.model.ModelKind
import com.mexxz.enhancer.model.OutputFormatPreset
import com.mexxz.enhancer.model.ParamMode
import com.mexxz.enhancer.model.QualityMode
import com.mexxz.enhancer.model.ScaleAspectMode
import com.mexxz.enhancer.model.UpdateDialogState
import com.mexxz.enhancer.model.UpscaleTarget
import com.mexxz.enhancer.ui.theme.MexxzAiViolet
import com.mexxz.enhancer.ui.theme.MexxzBg
import com.mexxz.enhancer.ui.theme.MexxzCrit
import com.mexxz.enhancer.ui.theme.MexxzCyan
import com.mexxz.enhancer.ui.theme.MexxzDim
import com.mexxz.enhancer.ui.theme.MexxzEmerald
import com.mexxz.enhancer.ui.theme.MexxzFg
import com.mexxz.enhancer.ui.theme.MexxzLine
import com.mexxz.enhancer.ui.theme.MexxzPanel
import com.mexxz.enhancer.ui.theme.MexxzPanelAlt
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class CapCutTool(val label: String, val icon: ImageVector) {
    CLIPS("Clips", Icons.Default.VideoLibrary),
    ADJUST("Adjust", Icons.Default.Tune),
    UPSCALE("Upscale", Icons.Default.Hd),
    FRAME_GEN("Frame Gen", Icons.Default.Speed),
    AI_STUDIO("AI Studio", Icons.Default.AutoAwesome),
    FORMAT("Format", Icons.Default.Movie),
    MODELS("Models", Icons.Default.Memory)
}

@Composable
fun MainScreen(
    vm: MainViewModel,
    onPickVideos: () -> Unit,
    onPickOnnxModel: () -> Unit
) {
    val state by vm.state.collectAsState()
    val thumbBitmaps by vm.thumbBitmaps.collectAsState()
    val ctx = LocalContext.current

    var activeTool by remember { mutableStateOf<CapCutTool?>(null) }
    var dismissExportCard by remember { mutableStateOf(false) }
    var showPreExportSheet by remember { mutableStateOf(false) }

    val jp = state.jobProgress
    LaunchedEffect(jp.running) {
        if (jp.running) {
            dismissExportCard = false
        }
    }

    if (state.currentScreen == AppScreen.EDITOR) {
        BackHandler {
            vm.openHome()
        }
    }

    val showExportBanner = jp.running || (!dismissExportCard && (jp.outputUri != null || jp.error != null || jp.cancelled))

    val shareDiagnostics = {
        val zip = vm.exportDiagnostics()
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", zip)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { ctx.startActivity(Intent.createChooser(send, "Share Mexxz Diagnostics")) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MexxzBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        if (state.currentScreen == AppScreen.HOME) {
            CapCutHomeScreen(
                state = state,
                thumbBitmaps = thumbBitmaps,
                onNewProject = onPickVideos,
                onContinueEditing = { vm.openEditor() },
                onOpenDraft = { vm.openDraft(it) },
                onDeleteDraft = { vm.deleteDraft(it.id) },
                onSelectTemplate = { title, sliders, target, interp ->
                    vm.setEnhancementsEnabled(true)
                    vm.updateSliders(sliders)
                    vm.setUpscaleTarget(target)
                    vm.setInterpEnabled(interp)
                    if (state.activeItem != null) {
                        vm.openEditor()
                    } else {
                        onPickVideos()
                    }
                },
                onCheckUpdates = { vm.checkForUpdates(manual = true) },
                onExportDiagnostics = { shareDiagnostics() }
            )
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                CapCutTopBar(
                    state = state,
                    onBackHome = { vm.openHome() },
                    onCheckUpdates = { vm.checkForUpdates(manual = true) },
                    onOpenUpscale = {
                        activeTool = if (activeTool == CapCutTool.UPSCALE) null else CapCutTool.UPSCALE
                    },
                    onOpenAi = {
                        activeTool = if (activeTool == CapCutTool.AI_STUDIO) null else CapCutTool.AI_STUDIO
                    },
                    onExportDiagnostics = { shareDiagnostics() },
                    onExport = {
                        showPreExportSheet = true
                    }
                )

                CapCutVideoStage(
                    state = state,
                    vm = vm,
                    onPickVideos = onPickVideos,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )

                CapCutTimelineDock(
                    state = state,
                    posFlow = vm.playbackPositionMs,
                    durFlow = vm.playbackDurationMs,
                    thumbBitmaps = thumbBitmaps,
                    vm = vm,
                    onPickVideos = onPickVideos,
                    onOpenTool = { tool -> activeTool = tool }
                )

                AnimatedVisibility(
                    visible = activeTool != null,
                    enter = expandVertically(expandFrom = Alignment.Bottom) + fadeIn(),
                    exit = shrinkVertically(shrinkTowards = Alignment.Bottom) + fadeOut()
                ) {
                    activeTool?.let { tool ->
                        CapCutToolSheet(
                            tool = tool,
                            state = state,
                            thumbBitmaps = thumbBitmaps,
                            vm = vm,
                            onPickVideos = onPickVideos,
                            onPickOnnxModel = onPickOnnxModel,
                            onOpenTool = { next -> activeTool = next },
                            onClose = { activeTool = null }
                        )
                    }
                }

                HorizontalDivider(thickness = 1.dp, color = MexxzLine)

                CapCutBottomNav(
                    activeTool = activeTool,
                    aiActive = state.aiEnhancedEnabled,
                    onSelectTool = { tool ->
                        activeTool = if (activeTool == tool) null else tool
                    }
                )
            }
        }

        AnimatedVisibility(
            visible = showExportBanner,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 12.dp, vertical = 72.dp)
        ) {
            CapCutExportOverlay(
                state = state,
                onPauseToggle = { vm.togglePauseExport() },
                onCancel = { vm.cancelExport() },
                onDismiss = { dismissExportCard = true },
                onPlayOutput = { outUri ->
                    val view = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(outUri, "video/*")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    runCatching { ctx.startActivity(view) }
                },
                onShareOutput = { outUri ->
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "video/*"
                        putExtra(Intent.EXTRA_STREAM, outUri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    runCatching { ctx.startActivity(Intent.createChooser(send, "Share Enhanced Video")) }
                }
            )
        }

        if (showPreExportSheet && state.activeItem != null) {
            PreExportReviewDialog(
                state = state,
                onDismiss = { showPreExportSheet = false },
                onStartRender = {
                    showPreExportSheet = false
                    dismissExportCard = false
                    vm.saveActiveDraft()
                    vm.startEnhancement()
                }
            )
        }

        if (state.updateState.updateInfo != null) {
            AppUpdateDialog(
                state = state.updateState,
                onDismiss = { vm.dismissUpdateDialog() },
                onUpdateNow = { vm.startUpdateDownload() }
            )
        }
    }
}

/**
 * CapCut-inspired crisp White Tile + Claude-style organic paint spots + Big Bold Black M.
 */
@Composable
fun MexxzLogoMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Crisp white rounded squircle card
        drawRoundRect(
            color = Color(0xFFFFFFFF),
            cornerRadius = CornerRadius(w * 0.25f, h * 0.25f)
        )

        // Soft organic Claude-style terracotta / warm paint spots in background
        drawCircle(
            color = Color(0xFFD97757).copy(alpha = 0.34f),
            radius = w * 0.24f,
            center = Offset(w * 0.26f, h * 0.28f)
        )
        drawCircle(
            color = Color(0xFFE98A56).copy(alpha = 0.28f),
            radius = w * 0.21f,
            center = Offset(w * 0.74f, h * 0.26f)
        )
        drawCircle(
            color = Color(0xFFD97757).copy(alpha = 0.26f),
            radius = w * 0.23f,
            center = Offset(w * 0.72f, h * 0.74f)
        )
        drawCircle(
            color = Color(0xFF38BDF8).copy(alpha = 0.20f),
            radius = w * 0.19f,
            center = Offset(w * 0.25f, h * 0.75f)
        )
        drawCircle(
            color = Color(0xFFD97757).copy(alpha = 0.55f),
            radius = w * 0.055f,
            center = Offset(w * 0.82f, h * 0.48f)
        )

        // Big bold black geometric M with subtle angular split-ribbon cut
        val leftRib = Path().apply {
            moveTo(w * 0.17f, h * 0.78f)
            lineTo(w * 0.17f, h * 0.21f)
            lineTo(w * 0.35f, h * 0.21f)
            lineTo(w * 0.50f, h * 0.47f)
            lineTo(w * 0.43f, h * 0.60f)
            lineTo(w * 0.32f, h * 0.43f)
            lineTo(w * 0.32f, h * 0.78f)
            close()
        }
        val rightRib = Path().apply {
            moveTo(w * 0.83f, h * 0.78f)
            lineTo(w * 0.68f, h * 0.78f)
            lineTo(w * 0.68f, h * 0.43f)
            lineTo(w * 0.50f, h * 0.71f)
            lineTo(w * 0.42f, h * 0.59f)
            lineTo(w * 0.66f, h * 0.21f)
            lineTo(w * 0.83f, h * 0.21f)
            close()
        }
        drawPath(path = leftRib, color = Color(0xFF0A0C10))
        drawPath(path = rightRib, color = Color(0xFF0A0C10))
    }
}

@Composable
private fun CapCutTopBar(
    state: MainUiState,
    onBackHome: () -> Unit,
    onCheckUpdates: () -> Unit,
    onOpenUpscale: () -> Unit,
    onOpenAi: () -> Unit,
    onExportDiagnostics: () -> Unit,
    onExport: () -> Unit
) {
    val item = state.activeItem
    val outSpec = remember(item?.width, item?.height, item?.fps, state.upscaleTarget, state.aspectMode, state.interpEnabled, state.interpMultiplier) {
        if (item == null) {
            state.upscaleTarget.label
        } else {
            val (outW, outH) = FormatPresets.computeTargetDimensions(item.width, item.height, state.upscaleTarget, state.aspectMode)
            val outFps = if (state.interpEnabled) (item.fps * state.interpMultiplier.factor).roundToInt() else item.fps.roundToInt()
            "${outW}×${outH}·${outFps}p"
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .background(MexxzBg)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBackHome, modifier = Modifier.size(30.dp)) {
            Icon(Icons.Default.ArrowBack, contentDescription = "Home", tint = MexxzFg, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(4.dp))
        MexxzLogoMark(modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(7.dp))
        Column {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    "MEXXZ",
                    color = MexxzFg,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.2.sp
                )
                Text(
                    "v${BuildConfig.VERSION_NAME}",
                    color = MexxzCyan,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(MexxzPanelAlt)
                        .clickable { onCheckUpdates() }
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
            Text(
                state.updateState.statusNote ?: state.gpu?.socModel?.take(18) ?: "Studio Engine",
                color = MexxzDim,
                fontSize = 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(Modifier.weight(1f))

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(MexxzPanelAlt)
                .border(1.dp, MexxzLine, RoundedCornerShape(8.dp))
                .clickable { onOpenUpscale() }
                .padding(horizontal = 7.dp, vertical = 5.dp)
        ) {
            Text(
                outSpec,
                color = MexxzFg,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(Modifier.width(5.dp))

        val aiReady = state.aiKeyVerified || state.aiApiKey.isNotBlank()
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(
                    if (state.aiEnhancedEnabled) MexxzAiViolet.copy(alpha = 0.22f) else MexxzPanelAlt
                )
                .border(1.dp, if (state.aiEnhancedEnabled) MexxzAiViolet else MexxzLine, RoundedCornerShape(8.dp))
                .clickable { onOpenAi() }
                .padding(horizontal = 7.dp, vertical = 5.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                state.aiEnhancedEnabled -> MexxzAiViolet
                                aiReady -> MexxzEmerald
                                else -> MexxzDim
                            }
                        )
                )
                Text(
                    "AI",
                    color = if (state.aiEnhancedEnabled) MexxzAiViolet else MexxzFg,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        IconButton(onClick = onCheckUpdates, modifier = Modifier.size(28.dp)) {
            Icon(
                Icons.Default.SystemUpdate,
                contentDescription = "Check Updates",
                tint = if (state.updateState.isChecking) MexxzCyan else MexxzDim,
                modifier = Modifier.size(16.dp)
            )
        }

        IconButton(onClick = onExportDiagnostics, modifier = Modifier.size(28.dp)) {
            Icon(Icons.Default.BugReport, contentDescription = "Diagnostics", tint = MexxzDim, modifier = Modifier.size(16.dp))
        }

        val canExport = state.activeItem != null && !state.jobProgress.running
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(
                    if (canExport) Brush.horizontalGradient(listOf(MexxzCyan, MexxzEmerald))
                    else Brush.horizontalGradient(listOf(MexxzPanelAlt, MexxzPanelAlt))
                )
                .clickable(enabled = canExport) { onExport() }
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(
                    Icons.Default.Upload,
                    contentDescription = "Export",
                    tint = if (canExport) Color(0xFF041215) else MexxzDim,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    if (state.jobProgress.running) "${(state.jobProgress.fraction * 100).roundToInt()}%" else "Export",
                    color = if (canExport) Color(0xFF041215) else MexxzDim,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

@Composable
private fun CapCutVideoStage(
    state: MainUiState,
    vm: MainViewModel,
    onPickVideos: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    var crossedMid by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = modifier
            .background(MexxzBg)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        if (state.activeItem == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF030407))
                    .clickable { onPickVideos() },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(Brush.verticalGradient(listOf(MexxzPanelAlt, MexxzPanel)))
                        .border(1.dp, MexxzCyan.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                        .padding(horizontal = 30.dp, vertical = 26.dp)
                ) {
                    MexxzLogoMark(modifier = Modifier.size(56.dp))
                    Text("New Project", color = MexxzFg, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text("Tap to import video • Zero-Lag GPU Preview", color = MexxzDim, fontSize = 11.sp)
                }
            }
        } else {
            val item = state.activeItem!!
            val cropRect = remember(item.width, item.height, state.aspectMode) {
                FormatPresets.computeCropRect(item.width, item.height, state.aspectMode)
            }
            val videoAspect = (cropRect[2].toFloat() / cropRect[3].coerceAtLeast(1).toFloat()).coerceIn(0.25f, 4.0f)
            val availW = maxWidth
            val availH = maxHeight
            val availAspect = (availW / availH).coerceAtLeast(0.1f)
            val (boxW, boxH) = if (videoAspect > availAspect) {
                availW to (availW / videoAspect)
            } else {
                (availH * videoAspect) to availH
            }

            val density = LocalDensity.current
            val boxWidthPx = with(density) { boxW.toPx() }.coerceAtLeast(1f)
            val boxHeightPx = with(density) { boxH.toPx() }.coerceAtLeast(1f)
            val handleHalfPx = with(density) { 15.dp.toPx() }
            val lineHalfPx = with(density) { 1.dp.toPx() }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF030407)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(boxW, boxH)
                        .clip(RoundedCornerShape(6.dp))
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { context ->
                            GLSurfaceView(context).apply {
                                setEGLContextClientVersion(3)
                                val view = this
                                val renderer = PreviewGlRenderer(
                                    onSurfaceReady = { surf -> vm.onPreviewSurfaceReady(surf) },
                                    onFrameAvailableCallback = { view.requestRender() }
                                )
                                setRenderer(renderer)
                                renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY
                                vm.attachPreviewRenderer(renderer) { view.requestRender() }
                            }
                        }
                    )

                    if (state.compareMode == CompareMode.SPLIT) {
                        val splitX = state.splitPosition * boxWidthPx

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(boxWidthPx) {
                                    detectHorizontalDragGestures { change, _ ->
                                        change.consume()
                                        val next = (change.position.x / boxWidthPx).coerceIn(0f, 1f)
                                        val nearMid = abs(next - 0.5f) < 0.025f
                                        if (nearMid && !crossedMid) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            crossedMid = true
                                        } else if (!nearMid) {
                                            crossedMid = false
                                        }
                                        vm.setSplitPosition(if (nearMid) 0.5f else next)
                                    }
                                }
                        )

                        // GPU-translated split divider (no layout pass during drag!)
                        Box(
                            modifier = Modifier
                                .graphicsLayer { translationX = splitX - lineHalfPx }
                                .width(2.dp)
                                .fillMaxHeight()
                                .background(Brush.verticalGradient(listOf(MexxzCyan, MexxzEmerald)))
                        )

                        Box(
                            modifier = Modifier
                                .graphicsLayer {
                                    translationX = splitX - handleHalfPx
                                    translationY = boxHeightPx / 2f - handleHalfPx
                                }
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(0xD90A0D12))
                                .border(1.5.dp, MexxzCyan, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Code, contentDescription = "Slide", tint = MexxzCyan, modifier = Modifier.size(15.dp))
                        }

                        StageOverlayBadge(
                            text = "ORIGINAL",
                            color = MexxzFg,
                            modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                        )
                        StageOverlayBadge(
                            text = if (state.aiEnhancedEnabled) state.aiPresetBadge.ifBlank { "AI ENHANCED" } else "ENHANCED",
                            color = if (state.aiEnhancedEnabled) MexxzAiViolet else MexxzEmerald,
                            modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                        )
                    } else {
                        StageOverlayBadge(
                            text = when {
                                state.compareMode == CompareMode.ORIGINAL -> "ORIGINAL"
                                state.aiEnhancedEnabled -> "AI ENHANCED"
                                else -> "ENHANCED"
                            },
                            color = when {
                                state.compareMode == CompareMode.ORIGINAL -> MexxzDim
                                state.aiEnhancedEnabled -> MexxzAiViolet
                                else -> MexxzEmerald
                            },
                            modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                        )
                    }
                }

                // Bottom-left Compare Pill
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xC2090C10))
                        .border(1.dp, MexxzLine, RoundedCornerShape(16.dp))
                        .padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    CompareMode.entries.forEach { mode ->
                        val active = state.compareMode == mode
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) MexxzCyan.copy(alpha = 0.22f) else Color.Transparent)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    vm.setCompareMode(mode)
                                }
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                mode.label,
                                color = if (active) MexxzCyan else MexxzDim,
                                fontSize = 10.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                // Bottom-right Exact Output Resolution Badge
                val (outW, outH) = remember(item.width, item.height, state.upscaleTarget, state.aspectMode) {
                    FormatPresets.computeTargetDimensions(item.width, item.height, state.upscaleTarget, state.aspectMode)
                }
                StageOverlayBadge(
                    text = "${cropRect[2]}×${cropRect[3]} -> ${outW}×${outH}" + if (state.sdrToHdr) " · HDR10" else "",
                    color = if (state.sdrToHdr) MexxzCyan else MexxzFg,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp)
                )
            }
        }
    }
}

@Composable
private fun StageOverlayBadge(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(color = Color(0xB8080B0F), shape = RoundedCornerShape(6.dp), modifier = modifier) {
        Text(
            text = text,
            color = color,
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun TimecodeText(
    posFlow: StateFlow<Long>,
    durFlow: StateFlow<Long>,
    fallbackDurMs: Long,
    hasItem: Boolean,
    modifier: Modifier = Modifier
) {
    val pos by posFlow.collectAsState()
    val dur by durFlow.collectAsState()
    val total = dur.coerceAtLeast(fallbackDurMs).coerceAtLeast(0L)
    Text(
        text = "${formatMmSs(if (hasItem) pos else 0L)} / ${formatMmSs(if (hasItem) total else 0L)}",
        color = MexxzFg,
        fontSize = 11.sp,
        fontFamily = FontFamily.Monospace,
        modifier = modifier
    )
}

@Composable
private fun PlayheadNeedleOverlay(
    posFlow: StateFlow<Long>,
    totalMs: Long,
    trackWidthPx: Float
) {
    val pos by posFlow.collectAsState()
    val frac = (pos.toFloat() / totalMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
    Box(
        modifier = Modifier
            .graphicsLayer { translationX = frac * trackWidthPx }
            .width(2.dp)
            .fillMaxHeight()
            .background(Color.White)
    )
}

@Composable
private fun CapCutTimelineDock(
    state: MainUiState,
    posFlow: StateFlow<Long>,
    durFlow: StateFlow<Long>,
    thumbBitmaps: Map<String, ImageBitmap>,
    vm: MainViewModel,
    onPickVideos: () -> Unit,
    onOpenTool: (CapCutTool) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val item = state.activeItem
    val totalMs = (item?.durationMs ?: 0L).coerceAtLeast(1L)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MexxzPanel)
            .padding(top = 2.dp, bottom = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TimecodeText(
                posFlow = posFlow,
                durFlow = durFlow,
                fallbackDurMs = item?.durationMs ?: 0L,
                hasItem = item != null,
                modifier = Modifier.weight(1f)
            )

            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(if (item != null) MexxzFg else MexxzPanelAlt)
                    .clickable(enabled = item != null) { vm.togglePlayPause() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = "Play/Pause",
                    tint = if (item != null) Color.Black else MexxzDim,
                    modifier = Modifier.size(17.dp)
                )
            }

            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (item != null && (item.trimStartMs > 0L || item.trimEndMs < item.durationMs)) {
                    Text(
                        "Cut ${(item.activeDurationMs / 1000f).let { "%.1fs".format(it) }}",
                        color = MexxzCyan,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(MexxzCyan.copy(alpha = 0.14f))
                            .clickable { vm.updateTrimRange(0L, item.durationMs) }
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                }
                if (state.queue.size > 1) {
                    Text(
                        "${state.selectedIndex + 1}/${state.queue.size}",
                        color = MexxzCyan,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .clickable { onOpenTool(CapCutTool.CLIPS) }
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        vm.resetSliders()
                    },
                    enabled = item != null,
                    modifier = Modifier.size(26.dp)
                ) {
                    Icon(
                        Icons.Default.Refresh,
                        contentDescription = "Reset",
                        tint = if (item != null) MexxzDim else MexxzLine,
                        modifier = Modifier.size(15.dp)
                    )
                }
                IconButton(onClick = onPickVideos, modifier = Modifier.size(26.dp)) {
                    Icon(Icons.Default.Add, contentDescription = "Add", tint = MexxzEmerald, modifier = Modifier.size(17.dp))
                }
            }
        }

        // Interactive Filmstrip Track (Pre-decoded Bitmaps + GPU-translated Needle)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .padding(horizontal = 12.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF10131C))
                .border(1.dp, if (item != null) MexxzLine else MexxzLine.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
        ) {
            val density = LocalDensity.current
            val trackWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val trimStartFrac = if (item != null) (item.trimStartMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 0.92f) else 0f
            val trimEndFrac = if (item != null) (item.trimEndMs.toFloat() / totalMs.toFloat()).coerceIn(trimStartFrac + 0.04f, 1f) else 1f

            if (item == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable { onPickVideos() },
                    contentAlignment = Alignment.Center
                ) {
                    Text("+ Tap to add clip to timeline", color = MexxzDim, fontSize = 11.sp)
                }
            } else {
                // Zero-decode UI filmstrip from pre-cached ImageBitmaps
                val thumbs = item.timelineThumbs
                if (thumbs.isNotEmpty()) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        thumbs.forEach { path ->
                            val imgBmp = thumbBitmaps[path]
                            if (imgBmp != null) {
                                Image(
                                    bitmap = imgBmp,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.weight(1f).fillMaxHeight()
                                )
                            } else {
                                Box(modifier = Modifier.weight(1f).fillMaxHeight().background(MexxzPanelAlt))
                            }
                        }
                    }
                }

                // Dimmed Trim Curtains
                val startPx = trimStartFrac * trackWidthPx
                val endPx = trimEndFrac * trackWidthPx
                if (startPx > 1f) {
                    Box(
                        modifier = Modifier
                            .width(with(density) { startPx.toDp() })
                            .fillMaxHeight()
                            .background(Color(0xB3000000))
                    )
                }
                if (endPx < trackWidthPx - 1f) {
                    Box(
                        modifier = Modifier
                            .graphicsLayer { translationX = endPx }
                            .fillMaxSize()
                            .background(Color(0xB3000000))
                    )
                }

                Box(
                    modifier = Modifier
                        .graphicsLayer { translationX = startPx }
                        .width(with(density) { (endPx - startPx).coerceAtLeast(10f).toDp() })
                        .fillMaxHeight()
                        .border(1.8.dp, MexxzCyan, RoundedCornerShape(4.dp))
                )

                var lastScrubBucket by remember { mutableIntStateOf(-1) }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(item.id, totalMs, trackWidthPx) {
                            detectTapGestures { offset ->
                                val frac = (offset.x / trackWidthPx).coerceIn(0f, 1f)
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                vm.seekTo((frac * totalMs).toLong())
                            }
                        }
                        .pointerInput(item.id, totalMs, trackWidthPx) {
                            detectHorizontalDragGestures { change, _ ->
                                change.consume()
                                val frac = (change.position.x / trackWidthPx).coerceIn(0f, 1f)
                                val bucket = (frac * 18f).toInt()
                                if (bucket != lastScrubBucket) {
                                    lastScrubBucket = bucket
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                vm.seekTo((frac * totalMs).toLong())
                            }
                        }
                )

                // Left Trim Bracket
                Box(
                    modifier = Modifier
                        .graphicsLayer { translationX = (startPx - 2f).coerceAtLeast(0f) }
                        .width(14.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(topStart = 5.dp, bottomStart = 5.dp))
                        .background(Color.White)
                        .pointerInput(item.id, totalMs, trackWidthPx) {
                            detectHorizontalDragGestures { change, _ ->
                                change.consume()
                                val nextStart = ((startPx + change.position.x) / trackWidthPx).coerceIn(0f, 0.92f)
                                    .let { (it * totalMs).toLong() }
                                vm.updateTrimRange(nextStart, item.trimEndMs)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(modifier = Modifier.width(2.dp).height(18.dp).background(Color.Black))
                }

                // Right Trim Bracket
                val rightW = with(density) { 14.dp.toPx() }
                Box(
                    modifier = Modifier
                        .graphicsLayer { translationX = (endPx - rightW).coerceIn(0f, (trackWidthPx - rightW).coerceAtLeast(0f)) }
                        .width(14.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(topEnd = 5.dp, bottomEnd = 5.dp))
                        .background(Color.White)
                        .pointerInput(item.id, totalMs, trackWidthPx) {
                            detectHorizontalDragGestures { change, _ ->
                                change.consume()
                                val nextEnd = ((endPx - rightW + change.position.x) / trackWidthPx).coerceIn(0.05f, 1f)
                                    .let { (it * totalMs).toLong() }
                                vm.updateTrimRange(item.trimStartMs, nextEnd)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(modifier = Modifier.width(2.dp).height(18.dp).background(Color.Black))
                }

                // Isolated GPU-translated white playhead needle
                PlayheadNeedleOverlay(posFlow = posFlow, totalMs = totalMs, trackWidthPx = trackWidthPx)
            }
        }

        // Audio Waveform Strip
        if (item != null && item.hasAudio && item.waveformPeaks.isNotEmpty()) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(16.dp)
                    .padding(horizontal = 12.dp, vertical = 2.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFF0A1416))
            ) {
                val peaks = item.waveformPeaks
                val step = size.width / peaks.size.coerceAtLeast(1)
                val barW = (step * 0.56f).coerceAtLeast(2f)
                val sFrac = item.trimStartMs.toFloat() / totalMs
                val eFrac = item.trimEndMs.toFloat() / totalMs
                peaks.forEachIndexed { i, p ->
                    val h = (size.height * p).coerceAtLeast(2f)
                    val x = i * step + (step - barW) * 0.5f
                    val y = (size.height - h) * 0.5f
                    val activeBar = (i.toFloat() / peaks.size) in sFrac..eFrac
                    drawRect(
                        color = if (activeBar) MexxzEmerald.copy(alpha = 0.78f) else MexxzDim.copy(alpha = 0.28f),
                        topLeft = Offset(x, y),
                        size = Size(barW, h)
                    )
                }
            }
        }

        // Multi-track FX Ribbon
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 3.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val fxColor = when {
                state.aiEnhancedEnabled -> MexxzAiViolet
                state.enhancementsEnabled -> MexxzEmerald
                else -> MexxzDim
            }
            val fxText = when {
                state.aiEnhancedEnabled -> "✦ ${state.aiPresetBadge.ifBlank { "AI Studio Active" }}"
                state.enhancementsEnabled -> "✦ ${state.paramMode.label} · Detail ${state.sliders.recoverDetails}"
                else -> "Enhancements Off"
            }
            TimelineLanePill(fxText, fxColor) { onOpenTool(if (state.aiEnhancedEnabled) CapCutTool.AI_STUDIO else CapCutTool.ADJUST) }
            TimelineLanePill(
                if (state.interpEnabled) "⚡ Frame Gen ${state.interpMultiplier.label}" else "⚡ Frame Gen Off",
                if (state.interpEnabled) MexxzCyan else MexxzDim
            ) { onOpenTool(CapCutTool.FRAME_GEN) }
            TimelineLanePill(
                "Scale ${state.upscaleTarget.label}" + if (state.aspectMode != ScaleAspectMode.SOURCE) " · ${state.aspectMode.label}" else "",
                MexxzEmerald
            ) { onOpenTool(CapCutTool.UPSCALE) }
            TimelineLanePill(
                "${state.outputPreset.label.substringBefore(" (")} · ${state.container.label}",
                MexxzDim
            ) { onOpenTool(CapCutTool.FORMAT) }
        }
    }
}

@Composable
private fun TimelineLanePill(
    text: String,
    accent: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(accent.copy(alpha = 0.14f))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(5.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(text = text, color = accent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun CapCutToolSheet(
    tool: CapCutTool,
    state: MainUiState,
    thumbBitmaps: Map<String, ImageBitmap>,
    vm: MainViewModel,
    onPickVideos: () -> Unit,
    onPickOnnxModel: () -> Unit,
    onOpenTool: (CapCutTool) -> Unit,
    onClose: () -> Unit
) {
    val accent = if (tool == CapCutTool.AI_STUDIO) MexxzAiViolet else MexxzCyan

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MexxzPanelAlt)
            .border(1.dp, MexxzLine)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .background(MexxzPanel)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(tool.icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text(tool.label, color = MexxzFg, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            IconButton(onClick = onClose, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Collapse", tint = MexxzDim, modifier = Modifier.size(20.dp))
            }
        }

        HorizontalDivider(thickness = 1.dp, color = MexxzLine)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 145.dp, max = 250.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (tool) {
                CapCutTool.CLIPS -> ClipsToolPanel(state, thumbBitmaps, vm, onPickVideos)
                CapCutTool.ADJUST -> AdjustToolPanel(state, vm)
                CapCutTool.UPSCALE -> UpscaleToolPanel(state, vm) { onOpenTool(CapCutTool.MODELS) }
                CapCutTool.FRAME_GEN -> FrameGenToolPanel(state, vm)
                CapCutTool.AI_STUDIO -> AiStudioToolPanel(state, vm)
                CapCutTool.FORMAT -> FormatToolPanel(state, vm)
                CapCutTool.MODELS -> ModelsToolPanel(state, vm, onPickOnnxModel)
            }
        }
    }
}

@Composable
private fun CapCutBottomNav(
    activeTool: CapCutTool?,
    aiActive: Boolean,
    onSelectTool: (CapCutTool) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .background(MexxzBg)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        CapCutTool.entries.forEach { tool ->
            val selected = activeTool == tool
            val activeTint = when {
                tool == CapCutTool.AI_STUDIO && (selected || aiActive) -> MexxzAiViolet
                selected -> MexxzCyan
                else -> MexxzDim
            }

            Column(
                modifier = Modifier
                    .width(66.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) activeTint.copy(alpha = 0.14f) else Color.Transparent)
                    .clickable { onSelectTool(tool) }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(tool.icon, contentDescription = tool.label, tint = activeTint, modifier = Modifier.size(19.dp))
                Text(
                    text = tool.label,
                    color = if (selected) MexxzFg else activeTint,
                    fontSize = 10.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun ClipsToolPanel(
    state: MainUiState,
    thumbBitmaps: Map<String, ImageBitmap>,
    vm: MainViewModel,
    onPickVideos: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Project Clips (${state.queue.size})", color = MexxzFg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Button(
            onClick = onPickVideos,
            colors = ButtonDefaults.buttonColors(containerColor = MexxzEmerald, contentColor = Color(0xFF04140B))
        ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text("Add Clips", fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }

    if (state.queue.isEmpty()) {
        Text("No videos imported yet. Tap Add Clips to load MP4/MKV/MOV footage.", color = MexxzDim, fontSize = 11.sp)
    } else {
        state.queue.forEachIndexed { idx, item ->
            val selected = idx == state.selectedIndex
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) MexxzCyan.copy(alpha = 0.14f) else MexxzPanel)
                    .border(1.dp, if (selected) MexxzCyan else MexxzLine, RoundedCornerShape(10.dp))
                    .clickable { vm.selectVideo(idx) }
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val bmp = item.thumbnailPath?.let { thumbBitmaps[it] }
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(52.dp, 34.dp).clip(RoundedCornerShape(6.dp))
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(item.name, color = MexxzFg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${item.width}×${item.height} · ${item.fps.roundToInt()}fps · ${formatMmSs(item.durationMs)}" +
                            if (item.rotationDegrees != 0) " · ${item.rotationDegrees}°" else "",
                        color = MexxzDim,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
                IconButton(onClick = { vm.removeVideo(idx) }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = "Remove", tint = MexxzCrit, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun AdjustToolPanel(state: MainUiState, vm: MainViewModel) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Master Restoration", color = MexxzFg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IconButton(onClick = { vm.saveCurrentAsPreset() }, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Default.BookmarkAdd, contentDescription = "Save Preset", tint = MexxzAiViolet, modifier = Modifier.size(17.dp))
            }
            Switch(
                checked = state.enhancementsEnabled,
                onCheckedChange = { vm.setEnhancementsEnabled(it) },
                colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF04140B), checkedTrackColor = MexxzEmerald)
            )
        }
    }

    if (state.savedAiPresets.isNotEmpty()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            state.savedAiPresets.forEach { card ->
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(MexxzAiViolet.copy(alpha = 0.14f))
                        .border(1.dp, MexxzAiViolet.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .clickable { vm.applyPresetCard(card) }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(card.name, color = MexxzFg, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Delete Preset",
                        tint = MexxzDim,
                        modifier = Modifier.size(12.dp).clickable { vm.deletePresetCard(card.id) }
                    )
                }
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ParamMode.entries.forEach { mode ->
            val selected = state.paramMode == mode
            val tint = if (mode == ParamMode.AI_STUDIO) MexxzAiViolet else MexxzEmerald
            FilterChip(
                selected = selected,
                onClick = { vm.setParamMode(mode) },
                label = { Text(mode.label, fontSize = 11.sp) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = tint.copy(alpha = 0.2f), selectedLabelColor = tint)
            )
        }

        OutlinedButton(
            onClick = { vm.analyzeActiveVideo() },
            enabled = state.activeItem != null && !state.isAnalyzing
        ) {
            Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text(if (state.isAnalyzing) "Analyzing..." else "Auto Estimate", fontSize = 11.sp)
        }
    }

    val s = state.sliders
    SliderRow("Recover Details", s.recoverDetails) { vm.updateSliders(s.copy(recoverDetails = it)) }
    SliderRow("Revert Compression", s.revertCompression) { vm.updateSliders(s.copy(revertCompression = it)) }
    SliderRow("Sharpen", s.sharpen) { vm.updateSliders(s.copy(sharpen = it)) }
    SliderRow("Reduce Noise", s.reduceNoise) { vm.updateSliders(s.copy(reduceNoise = it)) }
    SliderRow("Deblur", s.deblur) { vm.updateSliders(s.copy(deblur = it)) }
    SliderRow("Dehalo", s.dehalo) { vm.updateSliders(s.copy(dehalo = it)) }
    SliderRow("Recover Original", s.recoverOriginal) { vm.updateSliders(s.copy(recoverOriginal = it)) }
    FloatSliderRow("Contrast", state.contrast, 0.7f..1.4f) { vm.updateColorGrade(it, state.saturation) }
    FloatSliderRow("Saturation", state.saturation, 0.6f..1.5f) { vm.updateColorGrade(state.contrast, it) }
}

@Composable
private fun UpscaleToolPanel(
    state: MainUiState,
    vm: MainViewModel,
    onOpenModels: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Target Output Resolution", color = MexxzDim, fontSize = 11.sp)
        val activeModel = state.models.firstOrNull { it.id == state.selectedEnhanceModelId }?.name ?: "Core SR"
        Text(
            "Engine: $activeModel",
            color = MexxzCyan,
            fontSize = 10.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(MexxzPanel)
                .clickable { onOpenModels() }
                .padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        UpscaleTarget.entries.forEach { t ->
            val selected = state.upscaleTarget == t
            FilterChip(
                selected = selected,
                onClick = { vm.setUpscaleTarget(t) },
                label = { Text(t.label, fontSize = 11.sp) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MexxzCyan.copy(alpha = 0.2f), selectedLabelColor = MexxzCyan)
            )
        }
    }

    Text("Aspect Framing (Crop Black Bars / Fit)", color = MexxzDim, fontSize = 11.sp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ScaleAspectMode.entries.forEach { aspect ->
            val selected = state.aspectMode == aspect
            FilterChip(
                selected = selected,
                onClick = { vm.setAspectMode(aspect) },
                label = { Text(aspect.label, fontSize = 11.sp) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MexxzEmerald.copy(alpha = 0.2f), selectedLabelColor = MexxzEmerald)
            )
        }
    }

    Text("Quality Profile", color = MexxzDim, fontSize = 11.sp)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        QualityMode.entries.forEach { q ->
            val selected = state.qualityMode == q
            FilterChip(
                selected = selected,
                onClick = { vm.setQualityMode(q) },
                label = { Text(q.label, fontSize = 11.sp) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MexxzEmerald.copy(alpha = 0.2f), selectedLabelColor = MexxzEmerald)
            )
        }
    }

    state.activeItem?.let { item ->
        val crop = FormatPresets.computeCropRect(item.width, item.height, state.aspectMode)
        val (outW, outH) = FormatPresets.computeTargetDimensions(item.width, item.height, state.upscaleTarget, state.aspectMode)
        Text(
            "Scale: ${crop[2]}×${crop[3]} -> ${outW}×${outH} (true ${state.aspectMode.label})",
            color = MexxzCyan,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
private fun FrameGenToolPanel(state: MainUiState, vm: MainViewModel) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Motion Frame Interpolation", color = MexxzFg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text("Scene-cut guarded optical flow (MAD 0.12)", color = MexxzDim, fontSize = 10.sp)
        }
        Switch(
            checked = state.interpEnabled,
            onCheckedChange = { vm.setInterpEnabled(it) },
            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF04140B), checkedTrackColor = MexxzCyan)
        )
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        InterpMultiplier.entries.forEach { mult ->
            val selected = state.interpMultiplier == mult
            FilterChip(
                selected = selected,
                enabled = state.interpEnabled,
                onClick = { vm.setInterpMultiplier(mult) },
                label = { Text(mult.label, fontSize = 11.sp) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MexxzCyan.copy(alpha = 0.22f), selectedLabelColor = MexxzCyan)
            )
        }
    }

    state.activeItem?.let { item ->
        val outFps = if (state.interpEnabled) item.fps * state.interpMultiplier.factor else item.fps
        Text(
            "Frame rate: ${item.fps.roundToInt()} fps -> ${outFps.roundToInt()} fps",
            color = if (state.interpEnabled) MexxzCyan else MexxzDim,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
private fun AiStudioToolPanel(state: MainUiState, vm: MainViewModel) {
    var showKey by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Google AI Studio Mastering", color = MexxzFg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text("Scans 3 keyframes across trim & auto-discovers Gemini 3.5", color = MexxzDim, fontSize = 10.sp)
        }
        Switch(
            checked = state.aiEnhancedEnabled,
            onCheckedChange = { vm.setAiEnhancedEnabled(it) },
            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF140724), checkedTrackColor = MexxzAiViolet)
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = state.aiApiKey,
            onValueChange = { vm.setAiApiKey(it) },
            label = { Text("AI Studio API Key (AIza...)", fontSize = 11.sp) },
            singleLine = true,
            leadingIcon = { Icon(Icons.Default.Key, contentDescription = null, tint = MexxzAiViolet, modifier = Modifier.size(16.dp)) },
            trailingIcon = {
                IconButton(onClick = { showKey = !showKey }) {
                    Icon(
                        imageVector = if (showKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = "Show/Hide Key",
                        tint = MexxzDim,
                        modifier = Modifier.size(16.dp)
                    )
                }
            },
            visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
            modifier = Modifier.weight(1f)
        )

        Button(
            onClick = { vm.verifyAiKey() },
            enabled = !state.isTestingAiKey,
            colors = ButtonDefaults.buttonColors(containerColor = MexxzPanel, contentColor = MexxzAiViolet)
        ) {
            Text(if (state.isTestingAiKey) "..." else "Verify", fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }

    if (state.aiKeyStatus.isNotBlank()) {
        Text(state.aiKeyStatus, color = if (state.aiKeyVerified) MexxzEmerald else MexxzCrit, fontSize = 10.sp)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        state.availableAiModels.forEach { modelId ->
            val selected = state.aiModelId == modelId
            FilterChip(
                selected = selected,
                onClick = { vm.setAiModelId(modelId) },
                label = { Text(modelId, fontSize = 10.sp) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MexxzAiViolet.copy(alpha = 0.22f), selectedLabelColor = MexxzAiViolet)
            )
        }
    }

    val quickPrompts = listOf(
        "Cinematic 4K" to "Crisp cinematic 4K master, rich contrast, clean shadows, natural skin tones",
        "Anime Clean" to "Razor sharp anime lines, remove banding and compression, vibrant colors",
        "Night Clean" to "Remove low-light sensor noise, lift shadow detail without haloing",
        "Sports Crisp" to "Sharp motion clarity, remove bitrate blocking, vivid daylight color"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        quickPrompts.forEach { (title, prompt) ->
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(MexxzPanel)
                    .border(1.dp, MexxzLine, RoundedCornerShape(8.dp))
                    .clickable { vm.setAiPrompt(prompt) }
                    .padding(horizontal = 9.dp, vertical = 5.dp)
            ) {
                Text(title, color = MexxzFg, fontSize = 10.sp)
            }
        }
    }

    OutlinedTextField(
        value = state.aiPrompt,
        onValueChange = { vm.setAiPrompt(it) },
        label = { Text("Mastering Direction", fontSize = 11.sp) },
        minLines = 2,
        maxLines = 3,
        modifier = Modifier.fillMaxWidth()
    )

    Button(
        onClick = { vm.masterWithAiStudio() },
        enabled = state.activeItem != null && !state.isAiMastering,
        colors = ButtonDefaults.buttonColors(containerColor = MexxzAiViolet, contentColor = Color(0xFF140724)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            if (state.isAiMastering) "Scanning 3 Keyframes..." else "3-Keyframe AI Scan & Master",
            fontSize = 12.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }

    if (state.aiCritique.isNotBlank()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(MexxzAiViolet.copy(alpha = 0.1f))
                .border(1.dp, MexxzAiViolet.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                .padding(8.dp)
        ) {
            Text(state.aiCritique, color = MexxzFg, fontSize = 11.sp)
        }
    }

    if (state.savedAiPresets.isNotEmpty()) {
        Text("Saved AI Presets", color = MexxzDim, fontSize = 10.sp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            state.savedAiPresets.forEach { card ->
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(MexxzPanel)
                        .border(1.dp, MexxzAiViolet.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                        .clickable { vm.applyPresetCard(card) }
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(card.name, color = MexxzAiViolet, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Remove",
                        tint = MexxzDim,
                        modifier = Modifier.size(12.dp).clickable { vm.deletePresetCard(card.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun FormatToolPanel(state: MainUiState, vm: MainViewModel) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("SDR -> HDR10 (PQ BT.2020)", color = MexxzFg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text("Hardware 10-bit HEVC pipeline", color = MexxzDim, fontSize = 10.sp)
        }
        Switch(
            checked = state.sdrToHdr,
            onCheckedChange = { vm.setSdrToHdr(it) },
            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF04140B), checkedTrackColor = MexxzCyan)
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutputFormatPreset.entries.forEach { p ->
            val selected = state.outputPreset == p
            FilterChip(
                selected = selected,
                onClick = { vm.setOutputPreset(p) },
                label = { Text(p.label, fontSize = 10.sp) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MexxzEmerald.copy(alpha = 0.2f), selectedLabelColor = MexxzEmerald)
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ContainerFormat.entries.forEach { c ->
            val selected = state.container == c
            FilterChip(selected = selected, onClick = { vm.setContainer(c) }, label = { Text(c.label, fontSize = 11.sp) })
        }

        OutlinedTextField(
            value = state.bitrateText,
            onValueChange = { vm.setBitrateText(it) },
            label = { Text("Mbps", fontSize = 10.sp) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.width(88.dp)
        )

        Spacer(Modifier.weight(1f))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Audio", color = MexxzDim, fontSize = 11.sp)
            Spacer(Modifier.width(4.dp))
            Switch(
                checked = state.copyAudio,
                onCheckedChange = { vm.setCopyAudio(it) },
                colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF04140B), checkedTrackColor = MexxzEmerald)
            )
        }
    }
}

@Composable
private fun ModelsToolPanel(
    state: MainUiState,
    vm: MainViewModel,
    onImportOnnx: () -> Unit
) {
    state.gpu?.let { g ->
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(MexxzPanel)
                .border(1.dp, MexxzLine, RoundedCornerShape(8.dp))
                .padding(8.dp)
        ) {
            Text(
                "${g.socModel} · ${g.glRenderer} · ORT: ${g.ortProviders.joinToString(", ")}",
                color = MexxzDim,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("ONNX & Native Models", color = MexxzFg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Button(
            onClick = onImportOnnx,
            colors = ButtonDefaults.buttonColors(containerColor = MexxzEmerald, contentColor = Color(0xFF04140B))
        ) {
            Text("+ Import .onnx", fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }

    state.models.filter { it.kind == ModelKind.ENHANCE }.forEach { model ->
        val selected = model.id == state.selectedEnhanceModelId
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(if (selected) MexxzEmerald.copy(alpha = 0.14f) else MexxzPanel)
                .border(1.dp, if (selected) MexxzEmerald else MexxzLine, RoundedCornerShape(8.dp))
                .clickable { vm.selectEnhanceModel(model.id) }
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(model.name, color = MexxzFg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "${model.family} · ${model.scale}x · ${model.precision.uppercase()}",
                    color = MexxzDim,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
            if (!model.isBuiltInFallback) {
                IconButton(onClick = { vm.deleteModel(model) }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MexxzCrit, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun CapCutExportOverlay(
    state: MainUiState,
    onPauseToggle: () -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
    onPlayOutput: (android.net.Uri) -> Unit,
    onShareOutput: (android.net.Uri) -> Unit
) {
    val jp = state.jobProgress
    val pct = (jp.fraction * 100f).roundToInt()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xF2121620))
            .border(1.dp, if (jp.error != null) MexxzCrit else MexxzCyan.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                jp.phase + if (jp.running) " ($pct%)" else "",
                color = if (jp.error != null) MexxzCrit else MexxzFg,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            if (!jp.running) {
                IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = MexxzDim, modifier = Modifier.size(16.dp))
                }
            } else {
                Text(
                    if (jp.etaSeconds >= 0) "${jp.fps.roundToInt()} fps · ETA ${jp.etaSeconds}s" else "${jp.framesDone}/${jp.framesTotal}",
                    color = MexxzCyan,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        if (jp.running) {
            LinearProgressIndicator(
                progress = { jp.fraction },
                color = MexxzEmerald,
                trackColor = MexxzPanel,
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
            )
            if (jp.detail.isNotBlank()) {
                Text(jp.detail, color = MexxzDim, fontSize = 10.sp)
            }
            Text(
                "Bottleneck: ${jp.stageTimes.bottleneck} (${jp.framesDone}/${jp.framesTotal} frames)",
                color = MexxzDim,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onPauseToggle, modifier = Modifier.weight(1f)) {
                    Text(if (jp.paused) "Resume" else "Pause", fontSize = 11.sp)
                }
                OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) {
                    Text("Cancel", color = MexxzCrit, fontSize = 11.sp)
                }
            }
        } else if (jp.outputUri != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MexxzEmerald, modifier = Modifier.size(16.dp))
                Text(
                    "Saved to ${jp.outputDisplayPath ?: "Movies/MexxzEnhancer"}",
                    color = MexxzEmerald,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onPlayOutput(jp.outputUri) },
                    colors = ButtonDefaults.buttonColors(containerColor = MexxzEmerald, contentColor = Color(0xFF04140B)),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Play Video", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(onClick = { onShareOutput(jp.outputUri) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Share", fontSize = 11.sp)
                }
            }
        } else if (jp.error != null) {
            Text(jp.error, color = MexxzCrit, fontSize = 11.sp)
        }
    }
}

@Composable
private fun AppUpdateDialog(
    state: UpdateDialogState,
    onDismiss: () -> Unit,
    onUpdateNow: () -> Unit
) {
    val info = state.updateInfo ?: return

    Dialog(
        onDismissRequest = { if (!state.isDownloading) onDismiss() },
        properties = DialogProperties(dismissOnBackPress = !state.isDownloading, dismissOnClickOutside = !state.isDownloading)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(MexxzPanelAlt)
                .border(1.dp, MexxzCyan.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MexxzCyan.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = MexxzCyan, modifier = Modifier.size(22.dp))
                }
                Column {
                    Text("Update Available", color = MexxzFg, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                    Text(
                        "v${BuildConfig.VERSION_NAME} -> v${info.latestVersion}",
                        color = MexxzCyan,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Text("A newer release (${info.apkName}) is available on GitHub.", color = MexxzDim, fontSize = 12.sp)

            if (info.releaseNotes.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 140.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MexxzPanel)
                        .verticalScroll(rememberScrollState())
                        .padding(10.dp)
                ) {
                    Text(info.releaseNotes, color = MexxzFg, fontSize = 11.sp)
                }
            }

            if (state.isDownloading || state.downloadedApk != null) {
                LinearProgressIndicator(
                    progress = { state.progress.coerceIn(0f, 1f) },
                    color = MexxzEmerald,
                    trackColor = MexxzPanel,
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp))
                )
                Text(
                    "${(state.progress * 100).roundToInt()}% · ${state.bytesStatus}",
                    color = MexxzEmerald,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace
                )
            }

            if (state.needsInstallPermission) {
                Text(
                    "Allow \"Install unknown apps\" for Mexxz Enhancer in Settings, then tap Install Update.",
                    color = Color(0xFFF59E0B),
                    fontSize = 11.sp
                )
            }

            if (!state.errorMessage.isNullOrBlank()) {
                Text(state.errorMessage, color = MexxzCrit, fontSize = 11.sp)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onDismiss, enabled = !state.isDownloading, modifier = Modifier.weight(1f)) {
                    Text("Later", fontSize = 12.sp)
                }
                Button(
                    onClick = onUpdateNow,
                    enabled = !state.isDownloading,
                    colors = ButtonDefaults.buttonColors(containerColor = MexxzCyan, contentColor = Color(0xFF041215)),
                    modifier = Modifier.weight(1.4f)
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        when {
                            state.isDownloading -> "Downloading..."
                            state.needsInstallPermission -> "Install Update"
                            state.downloadedApk != null -> "Install Now"
                            else -> "Update Now"
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun SliderRow(
    label: String,
    value: Int,
    onChange: (Int) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var lastNotch by remember { mutableIntStateOf(-1) }

    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = MexxzFg, fontSize = 11.sp)
            Text("$value", color = MexxzCyan, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { raw ->
                val v = raw.roundToInt().coerceIn(0, 100)
                if ((v == 0 || v == 50 || v == 100) && lastNotch != v) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    lastNotch = v
                } else if (v != 0 && v != 50 && v != 100) {
                    lastNotch = -1
                }
                onChange(v)
            },
            valueRange = 0f..100f,
            colors = SliderDefaults.colors(
                thumbColor = MexxzCyan,
                activeTrackColor = MexxzCyan,
                inactiveTrackColor = MexxzLine
            ),
            modifier = Modifier.height(26.dp)
        )
    }
}

@Composable
private fun FloatSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = MexxzFg, fontSize = 11.sp)
            Text("%.2f".format(value), color = MexxzEmerald, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = MexxzEmerald,
                activeTrackColor = MexxzEmerald,
                inactiveTrackColor = MexxzLine
            ),
            modifier = Modifier.height(26.dp)
        )
    }
}

private fun formatMmSs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

@Composable
private fun CapCutHomeScreen(
    state: MainUiState,
    thumbBitmaps: Map<String, ImageBitmap>,
    onNewProject: () -> Unit,
    onContinueEditing: () -> Unit,
    onOpenDraft: (com.mexxz.enhancer.model.ProjectDraft) -> Unit,
    onDeleteDraft: (com.mexxz.enhancer.model.ProjectDraft) -> Unit,
    onSelectTemplate: (String, EnhancementSliders, UpscaleTarget, Boolean) -> Unit,
    onCheckUpdates: () -> Unit,
    onExportDiagnostics: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MexxzBg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MexxzLogoMark(modifier = Modifier.size(36.dp))
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Mexxz Studio",
                    color = MexxzFg,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    "v${BuildConfig.VERSION_NAME} · ${state.gpu?.socModel ?: "Adreno / NDK"}",
                    color = MexxzDim,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
            IconButton(onClick = onCheckUpdates, modifier = Modifier.size(34.dp)) {
                Icon(
                    Icons.Default.SystemUpdate,
                    contentDescription = "Check Updates",
                    tint = if (state.updateState.isChecking) MexxzCyan else MexxzDim
                )
            }
            IconButton(onClick = onExportDiagnostics, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Default.BugReport, contentDescription = "Diagnostics", tint = MexxzDim)
            }
        }

        // Hero "+ New Project" CapCut Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.linearGradient(listOf(MexxzCyan, MexxzEmerald)))
                .clickable { onNewProject() }
                .padding(horizontal = 20.dp, vertical = 22.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color(0x24000000)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = Color(0xFF041215), modifier = Modifier.size(28.dp))
                }
                Column {
                    Text(
                        "New Project",
                        color = Color(0xFF041215),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        "Import MP4/MOV/MKV • 4K Upscale, Frame Gen & AI Studio",
                        color = Color(0xCC041215),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        if (state.activeItem != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MexxzPanelAlt)
                    .border(1.dp, MexxzCyan.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                    .clickable { onContinueEditing() }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = MexxzCyan)
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Resume Active Timeline", color = MexxzCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text(state.activeItem!!.name, color = MexxzFg, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        Text("AI & Enhancement Templates", color = MexxzFg, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val templates = listOf(
                Triple("Cinematic 4K", EnhancementSliders(65, 55, 52, 25, 30, 8, 5), UpscaleTarget.P2160 to false),
                Triple("Anime Sharp", EnhancementSliders(80, 75, 68, 40, 20, 18, 0), UpscaleTarget.P2160 to false),
                Triple("60fps Sports", EnhancementSliders(60, 60, 58, 22, 42, 6, 0), UpscaleTarget.P1080 to true),
                Triple("Night Clean", EnhancementSliders(58, 68, 38, 70, 26, 10, 5), UpscaleTarget.P1440 to false)
            )
            templates.forEach { (title, sliders, cfg) ->
                Column(
                    modifier = Modifier
                        .width(134.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MexxzPanelAlt)
                        .border(1.dp, MexxzLine, RoundedCornerShape(14.dp))
                        .clickable { onSelectTemplate(title, sliders, cfg.first, cfg.second) }
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MexxzAiViolet, modifier = Modifier.size(18.dp))
                    Text(title, color = MexxzFg, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "${cfg.first.label}" + if (cfg.second) " · Frame Gen" else " · Restore",
                        color = MexxzDim,
                        fontSize = 10.sp
                    )
                }
            }
        }

        Text("Recent Projects (${state.drafts.size})", color = MexxzFg, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        if (state.drafts.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MexxzPanel)
                    .border(1.dp, MexxzLine, RoundedCornerShape(14.dp))
                    .padding(18.dp)
            ) {
                Text(
                    "No recent drafts yet. Import a clip or share any video from Gallery / YoutubeDownloader straight to Mexxz.",
                    color = MexxzDim,
                    fontSize = 12.sp
                )
            }
        } else {
            state.drafts.forEach { draft ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MexxzPanel)
                        .border(1.dp, MexxzLine, RoundedCornerShape(12.dp))
                        .clickable { onOpenDraft(draft) }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val bmp = draft.thumbnailPath?.let { thumbBitmaps[it] }
                    if (bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(64.dp, 42.dp).clip(RoundedCornerShape(8.dp))
                        )
                        Spacer(Modifier.width(10.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(draft.title, color = MexxzFg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${draft.width}×${draft.height} -> ${draft.upscaleTarget.label} · ${formatMmSs(draft.durationMs)}" +
                                if (draft.aiPresetBadge.isNotBlank()) " · ${draft.aiPresetBadge}" else "",
                            color = MexxzDim,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    IconButton(onClick = { onDeleteDraft(draft) }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete Draft", tint = MexxzDim, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun PreExportReviewDialog(
    state: MainUiState,
    onDismiss: () -> Unit,
    onStartRender: () -> Unit
) {
    val item = state.activeItem ?: return
    val (outW, outH) = FormatPresets.computeTargetDimensions(item.width, item.height, state.upscaleTarget, state.aspectMode)
    val outFps = if (state.interpEnabled) item.fps * state.interpMultiplier.factor else item.fps
    val userMbps = state.bitrateText.toFloatOrNull()
    val bps = FormatPresets.computeBitrateBps(outW, outH, outFps, userMbps, state.outputPreset)
    val estSizeMb = (bps / 8.0) * (item.activeDurationMs / 1000.0) / (1024.0 * 1024.0)
    val activeEngine = state.models.firstOrNull { it.id == state.selectedEnhanceModelId }?.name ?: "Middle-Bridge C++20"

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(MexxzPanelAlt)
                .border(1.dp, MexxzCyan.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Ready to Export", color = MexxzFg, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
            Text(item.name, color = MexxzDim, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MexxzPanel)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ReviewRow("Resolution", "${outW} × ${outH} (${state.aspectMode.label})")
                ReviewRow("Frame Rate", "${outFps.roundToInt()} fps" + if (state.interpEnabled) " (${state.interpMultiplier.label} Gen)" else "")
                ReviewRow("Active Clip", "${formatMmSs(item.activeDurationMs)} (${item.estimatedFrames} frames)")
                ReviewRow("Codec", state.outputPreset.label + if (state.sdrToHdr) " · HDR10" else "")
                ReviewRow("Engine", activeEngine)
                ReviewRow("Est. Size", "~%.1f MB (%.1f Mbps)".format(estSizeMb, bps / 1_000_000.0))
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text("Back", fontSize = 12.sp)
                }
                Button(
                    onClick = onStartRender,
                    colors = ButtonDefaults.buttonColors(containerColor = MexxzEmerald, contentColor = Color(0xFF04140B)),
                    modifier = Modifier.weight(1.4f)
                ) {
                    Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Start Render", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}

@Composable
private fun ReviewRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = MexxzDim, fontSize = 11.sp)
        Text(value, color = MexxzFg, fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold)
    }
}
