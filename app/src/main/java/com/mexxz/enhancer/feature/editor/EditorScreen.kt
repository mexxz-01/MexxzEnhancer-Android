package com.mexxz.enhancer.feature.editor

import android.opengl.GLSurfaceView
import androidx.annotation.OptIn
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.FilterVintage
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.mexxz.enhancer.core.model.StudioMediaKind
import com.mexxz.enhancer.core.network.BundleDownloadState
import com.mexxz.enhancer.model.CompareMode
import com.mexxz.enhancer.model.ScaleAspectMode
import com.mexxz.enhancer.ui.components.ProPillBadge
import com.mexxz.enhancer.ui.components.StudioSlider
import com.mexxz.enhancer.ui.theme.MexxzAiViolet
import com.mexxz.enhancer.ui.theme.MexxzBg
import com.mexxz.enhancer.ui.theme.MexxzCyan
import com.mexxz.enhancer.ui.theme.MexxzDim
import com.mexxz.enhancer.ui.theme.MexxzEmerald
import com.mexxz.enhancer.ui.theme.MexxzFg
import com.mexxz.enhancer.ui.theme.MexxzLine
import com.mexxz.enhancer.ui.theme.MexxzPanel
import com.mexxz.enhancer.ui.theme.MexxzPanelAlt
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class EditorDockTab(val title: String, val icon: ImageVector) {
    ENHANCE("Enhance", Icons.Default.AutoFixHigh),
    ADJUST("Adjust", Icons.Default.Tune),
    FILTERS("Filters", Icons.Default.FilterVintage),
    EFFECTS("Effects", Icons.Default.MovieFilter),
    AI_TOOLS("AI Tools", Icons.Default.AutoAwesome),
    AUDIO("Audio", Icons.Default.GraphicEq)
}

@OptIn(UnstableApi::class)
@Composable
fun EditorScreen(
    vm: StudioViewModel,
    initialTabIndex: Int = 0,
    onBackHome: () -> Unit,
    onOpenExport: () -> Unit,
    onOpenPaywall: () -> Unit
) {
    val media by vm.activeMedia.collectAsState()
    val edit by vm.editState.collectAsState()
    val canUndo by vm.canUndo.collectAsState()
    val canRedo by vm.canRedo.collectAsState()
    val compareMode by vm.compareMode.collectAsState()
    val splitPos by vm.splitPos.collectAsState()
    val holdOriginal by vm.holdOriginal.collectAsState()
    val entitlement by vm.entitlement.collectAsState()

    var selectedTab by remember(initialTabIndex) {
        mutableStateOf(EditorDockTab.entries.getOrElse(initialTabIndex) { EditorDockTab.ENHANCE })
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MexxzBg)
    ) {
        // Editor Top Bar: Back/Save Draft, Undo/Redo, Resolution Badge, Export CTA
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .background(MexxzBg)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = {
                vm.saveDraft()
                onBackHome()
            }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Save & Home", tint = MexxzFg)
            }

            IconButton(onClick = { vm.undo() }, enabled = canUndo, modifier = Modifier.size(34.dp)) {
                Icon(
                    Icons.AutoMirrored.Filled.Undo,
                    contentDescription = "Undo",
                    tint = if (canUndo) MexxzFg else MexxzLine,
                    modifier = Modifier.size(19.dp)
                )
            }
            IconButton(onClick = { vm.redo() }, enabled = canRedo, modifier = Modifier.size(34.dp)) {
                Icon(
                    Icons.AutoMirrored.Filled.Redo,
                    contentDescription = "Redo",
                    tint = if (canRedo) MexxzFg else MexxzLine,
                    modifier = Modifier.size(19.dp)
                )
            }

            Spacer(Modifier.weight(1f))

            media?.let { m ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(MexxzPanelAlt)
                        .border(1.dp, MexxzLine, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        "${m.width}×${m.height}" + if (m.kind == StudioMediaKind.VIDEO) " · ${m.fps.roundToInt()}p" else " · PHOTO",
                        color = MexxzCyan,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.width(8.dp))

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Brush.horizontalGradient(listOf(MexxzCyan, MexxzAiViolet)))
                    .clickable(enabled = media != null) { onOpenExport() }
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Default.Upload, contentDescription = "Export", tint = Color(0xFF060910), modifier = Modifier.size(14.dp))
                    Text("Export", color = Color(0xFF060910), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        // Center Preview Viewport with Split Slider + Hold-to-Compare
        val haptic = LocalHapticFeedback.current
        var crossedMid by remember { mutableStateOf(false) }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color(0xFF06070A)),
            contentAlignment = Alignment.Center
        ) {
            val item = media
            if (item == null) {
                Text("No media loaded", color = MexxzDim, fontSize = 13.sp)
            } else {
                val aspect = (item.width.toFloat() / item.height.coerceAtLeast(1).toFloat()).coerceIn(0.3f, 3.5f)
                val availAspect = (maxWidth / maxHeight).coerceAtLeast(0.1f)
                val (boxW, boxH) = if (aspect > availAspect) {
                    maxWidth to (maxWidth / aspect)
                } else {
                    (maxHeight * aspect) to maxHeight
                }
                val density = LocalDensity.current
                val boxWPx = with(density) { boxW.toPx() }.coerceAtLeast(1f)
                val boxHPx = with(density) { boxH.toPx() }.coerceAtLeast(1f)

                Box(modifier = Modifier.size(boxW, boxH)) {
                    if (item.kind == StudioMediaKind.VIDEO) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    useController = false
                                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                    player = vm.videoEngine.player
                                }
                            }
                        )
                    } else {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                GLSurfaceView(ctx).apply {
                                    setEGLContextClientVersion(3)
                                    setRenderer(vm.attachPhotoGlView(this))
                                    renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY
                                }
                            }
                        )
                    }

                    if (compareMode == CompareMode.SPLIT && !holdOriginal) {
                        val lineHalf = with(density) { 1.dp.toPx() }
                        val handleHalf = with(density) { 15.dp.toPx() }
                        val xPx = splitPos * boxWPx

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(boxWPx) {
                                    detectHorizontalDragGestures { change, _ ->
                                        change.consume()
                                        val next = (change.position.x / boxWPx).coerceIn(0f, 1f)
                                        val near = abs(next - 0.5f) < 0.025f
                                        if (near && !crossedMid) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            crossedMid = true
                                        } else if (!near) {
                                            crossedMid = false
                                        }
                                        vm.setSplitPos(if (near) 0.5f else next)
                                    }
                                }
                        )

                        Box(
                            modifier = Modifier
                                .graphicsLayer { translationX = xPx - lineHalf }
                                .width(2.dp)
                                .fillMaxHeight()
                                .background(Brush.verticalGradient(listOf(MexxzCyan, MexxzAiViolet)))
                        )

                        Box(
                            modifier = Modifier
                                .graphicsLayer {
                                    translationX = xPx - handleHalf
                                    translationY = boxHPx / 2f - handleHalf
                                }
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(0xD90E0E12))
                                .border(1.5.dp, MexxzCyan, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Code, contentDescription = "Split", tint = MexxzCyan, modifier = Modifier.size(15.dp))
                        }
                    }
                }

                // Compare pills bottom-left
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xC20E0E12))
                        .border(1.dp, MexxzLine, RoundedCornerShape(16.dp))
                        .padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    CompareMode.entries.forEach { m ->
                        val active = compareMode == m
                        Text(
                            text = m.label,
                            color = if (active) MexxzCyan else MexxzDim,
                            fontSize = 10.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) MexxzCyan.copy(alpha = 0.2f) else Color.Transparent)
                                .clickable { vm.setCompareMode(m) }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                // Hold-to-Compare Original button bottom-right
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (holdOriginal) MexxzCyan else Color(0xC20E0E12))
                        .border(1.dp, MexxzLine, RoundedCornerShape(16.dp))
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onPress = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    vm.setHoldOriginal(true)
                                    tryAwaitRelease()
                                    vm.setHoldOriginal(false)
                                }
                            )
                        }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(
                            Icons.Default.Compare,
                            contentDescription = "Hold for Original",
                            tint = if (holdOriginal) Color.Black else MexxzFg,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            if (holdOriginal) "ORIGINAL" else "Hold Compare",
                            color = if (holdOriginal) Color.Black else MexxzFg,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Video Playback & Scrub Bar
        if (media?.kind == StudioMediaKind.VIDEO) {
            VideoTransportBar(vm = vm, durationFallback = media?.durationMs ?: 0L)
        }

        // Tool Inspector Dock Content
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 175.dp, max = 255.dp)
                .background(MexxzPanelAlt)
                .border(1.dp, MexxzLine)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (selectedTab) {
                    EditorDockTab.ENHANCE -> EnhanceTab(vm, edit, entitlement.isPro, onOpenPaywall)
                    EditorDockTab.ADJUST -> AdjustTab(vm, edit)
                    EditorDockTab.FILTERS -> FiltersTab(vm, edit, entitlement.isPro, onOpenPaywall)
                    EditorDockTab.EFFECTS -> EffectsTab(vm, edit)
                    EditorDockTab.AI_TOOLS -> AiToolsTab(vm, edit, entitlement.isPro, onOpenPaywall)
                    EditorDockTab.AUDIO -> AudioTab(vm, edit)
                }
            }
        }

        HorizontalDivider(thickness = 1.dp, color = MexxzLine)

        // Bottom Tool Bar (Enhance, Adjust, Filters, Effects, AI Tools, Audio)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .background(MexxzBg)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            EditorDockTab.entries.forEach { tab ->
                val selected = selectedTab == tab
                val tint = when {
                    tab == EditorDockTab.AI_TOOLS && selected -> MexxzAiViolet
                    selected -> MexxzCyan
                    else -> MexxzDim
                }
                Column(
                    modifier = Modifier
                        .width(66.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) tint.copy(alpha = 0.14f) else Color.Transparent)
                        .clickable { selectedTab = tab }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(tab.icon, contentDescription = tab.title, tint = tint, modifier = Modifier.size(19.dp))
                    Text(tab.title, color = if (selected) MexxzFg else tint, fontSize = 10.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun VideoTransportBar(vm: StudioViewModel, durationFallback: Long) {
    val isPlaying by vm.isPlaying.collectAsState()
    val pos by vm.playbackPosMs.collectAsState()
    val dur by vm.playbackDurMs.collectAsState()
    val total = dur.coerceAtLeast(durationFallback).coerceAtLeast(1L)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MexxzPanel)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = { vm.togglePlayPause() }, modifier = Modifier.size(32.dp)) {
            Icon(
                if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = "Play/Pause",
                tint = MexxzFg
            )
        }
        Text(
            formatTimeMs(pos),
            color = MexxzFg,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace
        )
        Slider(
            value = pos.toFloat().coerceIn(0f, total.toFloat()),
            onValueChange = { vm.seekTo(it.toLong()) },
            valueRange = 0f..total.toFloat(),
            colors = SliderDefaults.colors(thumbColor = MexxzCyan, activeTrackColor = MexxzCyan, inactiveTrackColor = MexxzLine),
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp).height(24.dp)
        )
        Text(
            formatTimeMs(total),
            color = MexxzDim,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
private fun EnhanceTab(
    vm: StudioViewModel,
    edit: com.mexxz.enhancer.core.model.StudioEditState,
    isPro: Boolean,
    onOpenPaywall: () -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = { vm.applyAutoEnhance() },
            colors = ButtonDefaults.buttonColors(containerColor = MexxzCyan, contentColor = Color(0xFF041215)),
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text("One-Tap Auto Enhance", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
        }
        OutlinedButton(onClick = { vm.resetAdjustments() }) {
            Icon(Icons.Default.Refresh, contentDescription = "Reset", modifier = Modifier.size(15.dp))
        }
    }

    StudioSlider("Master Intensity", edit.adjustments.intensity, 0f..1f, MexxzCyan, { "${(it * 100).roundToInt()}%" }) { v ->
        vm.updateEdit(false) { it.copy(adjustments = it.adjustments.copy(intensity = v)) }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("2× AI Super-Resolution", color = MexxzFg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            if (!isPro) ProPillBadge()
        }
        Switch(
            checked = edit.ai.superRes2x,
            onCheckedChange = { want ->
                if (want && !isPro) onOpenPaywall() else vm.updateEdit { it.copy(ai = it.ai.copy(superRes2x = want)) }
            },
            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF041215), checkedTrackColor = MexxzAiViolet)
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        ScaleAspectMode.entries.forEach { aspect ->
            FilterChip(
                selected = edit.aspectMode == aspect,
                onClick = { vm.updateEdit { it.copy(aspectMode = aspect) } },
                label = { Text(aspect.label, fontSize = 10.sp) }
            )
        }
    }
}

@Composable
private fun AdjustTab(vm: StudioViewModel, edit: com.mexxz.enhancer.core.model.StudioEditState) {
    val a = edit.adjustments
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Filmic ACES HDR Curve", color = MexxzFg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Switch(
            checked = a.hdrToneMap,
            onCheckedChange = { en -> vm.updateEdit { it.copy(adjustments = it.adjustments.copy(hdrToneMap = en)) } },
            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF041215), checkedTrackColor = MexxzCyan)
        )
    }
    StudioSlider("Sharpness (CAS)", a.sharpness, 0f..1f) { v -> vm.updateEdit(false) { it.copy(adjustments = a.copy(sharpness = v)) } }
    StudioSlider("Denoise (Bilateral)", a.denoise, 0f..1f) { v -> vm.updateEdit(false) { it.copy(adjustments = a.copy(denoise = v)) } }
    StudioSlider("Exposure (EV)", a.exposure, -1f..1f) { v -> vm.updateEdit(false) { it.copy(adjustments = a.copy(exposure = v)) } }
    StudioSlider("Contrast", a.contrast, 0.6f..1.6f) { v -> vm.updateEdit(false) { it.copy(adjustments = a.copy(contrast = v)) } }
    StudioSlider("Brightness", a.brightness, -0.3f..0.3f) { v -> vm.updateEdit(false) { it.copy(adjustments = a.copy(brightness = v)) } }
    StudioSlider("Highlights", a.highlights, -1f..1f) { v -> vm.updateEdit(false) { it.copy(adjustments = a.copy(highlights = v)) } }
    StudioSlider("Shadows", a.shadows, -1f..1f) { v -> vm.updateEdit(false) { it.copy(adjustments = a.copy(shadows = v)) } }
    StudioSlider("Saturation", a.saturation, 0f..2f) { v -> vm.updateEdit(false) { it.copy(adjustments = a.copy(saturation = v)) } }
    StudioSlider("Vibrance", a.vibrance, -0.5f..1f) { v -> vm.updateEdit(false) { it.copy(adjustments = a.copy(vibrance = v)) } }
    StudioSlider("Warmth (Temp)", a.warmth, -1f..1f) { v -> vm.updateEdit(false) { it.copy(adjustments = a.copy(warmth = v)) } }
    StudioSlider("Tint", a.tint, -1f..1f) { v -> vm.updateEdit(false) { it.copy(adjustments = a.copy(tint = v)) } }
    StudioSlider("Black Point", a.blackPoint, -0.2f..0.2f) { v -> vm.updateEdit(false) { it.copy(adjustments = a.copy(blackPoint = v)) } }
    StudioSlider("White Point", a.whitePoint, 0.8f..1.2f) { v -> vm.updateEdit(false) { it.copy(adjustments = a.copy(whitePoint = v)) } }
}

@Composable
private fun FiltersTab(
    vm: StudioViewModel,
    edit: com.mexxz.enhancer.core.model.StudioEditState,
    isPro: Boolean,
    onOpenPaywall: () -> Unit
) {
    val catalog by vm.effectsCatalog.collectAsState()
    val dlStates by vm.downloadStates.collectAsState()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterCard("Original", "none", false, edit.lut.selectedId == "none", null) {
            vm.selectLut("none")
        }
        catalog.forEach { item ->
            FilterCard(
                name = item.name,
                category = item.category,
                isProBadge = item.isPro && !isPro,
                selected = edit.lut.selectedId == item.id,
                dlState = dlStates[item.id]
            ) {
                if (item.isPro && !isPro) {
                    onOpenPaywall()
                } else {
                    vm.selectLut(item.id)
                }
            }
        }
    }

    if (edit.lut.selectedId != "none") {
        StudioSlider("LUT Intensity (${edit.lut.selectedName})", edit.lut.intensity, 0f..1f, MexxzAiViolet, { "${(it * 100).roundToInt()}%" }) { v ->
            vm.selectLut(edit.lut.selectedId, intensity = v, pushUndo = false)
        }
    }
}

@Composable
private fun FilterCard(
    name: String,
    category: String,
    isProBadge: Boolean,
    selected: Boolean,
    dlState: BundleDownloadState?,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(96.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) MexxzAiViolet.copy(alpha = 0.2f) else MexxzPanel)
            .border(1.2.dp, if (selected) MexxzAiViolet else MexxzLine, RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(category, color = MexxzDim, fontSize = 9.sp)
            if (isProBadge) ProPillBadge()
        }
        Text(name, color = MexxzFg, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        if (dlState is BundleDownloadState.Downloading) {
            Text("${(dlState.progress * 100).roundToInt()}%", color = MexxzCyan, fontSize = 9.sp)
        }
    }
}

@Composable
private fun EffectsTab(vm: StudioViewModel, edit: com.mexxz.enhancer.core.model.StudioEditState) {
    val v = edit.vfx
    StudioSlider("Bloom / Halation", v.bloom, 0f..1f, MexxzAiViolet) { x -> vm.updateEdit(false) { it.copy(vfx = v.copy(bloom = x)) } }
    StudioSlider("Vignette", v.vignette, 0f..1f, MexxzCyan) { x -> vm.updateEdit(false) { it.copy(vfx = v.copy(vignette = x)) } }
    StudioSlider("Chromatic Aberration", v.chromaticAberration, 0f..1f, MexxzCyan) { x -> vm.updateEdit(false) { it.copy(vfx = v.copy(chromaticAberration = x)) } }
    StudioSlider("VHS / Retro", v.vhsRetro, 0f..1f, MexxzEmerald) { x -> vm.updateEdit(false) { it.copy(vfx = v.copy(vhsRetro = x)) } }
    StudioSlider("Glitch Pulses", v.glitch, 0f..1f, MexxzAiViolet) { x -> vm.updateEdit(false) { it.copy(vfx = v.copy(glitch = x)) } }
    StudioSlider("Film Grain", v.filmGrain, 0f..1f, MexxzEmerald) { x -> vm.updateEdit(false) { it.copy(vfx = v.copy(filmGrain = x)) } }
    StudioSlider("Radial Zoom Blur", v.radialBlur, 0f..1f, MexxzCyan) { x -> vm.updateEdit(false) { it.copy(vfx = v.copy(radialBlur = x)) } }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("Watermark / Badge Overlay", color = MexxzFg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Switch(
            checked = edit.overlay.watermarkEnabled,
            onCheckedChange = { vm.toggleWatermark(it) },
            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF041215), checkedTrackColor = MexxzCyan)
        )
    }
    if (edit.overlay.watermarkEnabled) {
        OutlinedTextField(
            value = edit.overlay.watermarkText,
            onValueChange = { vm.toggleWatermark(true, it) },
            label = { Text("Overlay Label", fontSize = 11.sp) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        StudioSlider("Overlay Opacity", edit.overlay.opacity, 0.1f..1f, MexxzCyan) { x ->
            vm.updateEdit(false) { it.copy(overlay = it.overlay.copy(opacity = x)) }
        }
    }
}

@Composable
private fun AiToolsTab(
    vm: StudioViewModel,
    edit: com.mexxz.enhancer.core.model.StudioEditState,
    isPro: Boolean,
    onOpenPaywall: () -> Unit
) {
    val apiKey by vm.aiApiKey.collectAsState()
    val modelId by vm.aiModelId.collectAsState()
    val models by vm.availableAiModels.collectAsState()
    val prompt by vm.aiPrompt.collectAsState()
    val status by vm.aiStatus.collectAsState()
    val busy by vm.isAiBusy.collectAsState()
    var showKey by remember { mutableStateOf(false) }

    Text("ML Kit Portrait & Face Polish", color = MexxzFg, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    StudioSlider("Portrait Background Blur (Bokeh)", edit.ai.portraitBlur, 0f..1f, MexxzCyan) { v ->
        vm.generatePortraitMaskAndApply(v, edit.ai.faceRetouch, edit.ai.eyeTeethClarity)
    }
    StudioSlider("Face Skin Smooth", edit.ai.faceRetouch, 0f..1f, MexxzAiViolet) { v ->
        vm.generatePortraitMaskAndApply(edit.ai.portraitBlur, v, edit.ai.eyeTeethClarity)
    }
    StudioSlider("Eye & Teeth Clarity", edit.ai.eyeTeethClarity, 0f..1f, MexxzEmerald) { v ->
        vm.generatePortraitMaskAndApply(edit.ai.portraitBlur, edit.ai.faceRetouch, v)
    }

    HorizontalDivider(thickness = 1.dp, color = MexxzLine)

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Google AI Studio (Gemini 3.5)", color = MexxzFg, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        if (!isPro) ProPillBadge(text = "BYOK FREE", modifier = Modifier.clickable { onOpenPaywall() })
    }

    OutlinedTextField(
        value = apiKey,
        onValueChange = { vm.setAiKey(it) },
        label = { Text("AI Studio API Key (AIza...)", fontSize = 11.sp) },
        singleLine = true,
        leadingIcon = { Icon(Icons.Default.Key, contentDescription = null, tint = MexxzAiViolet, modifier = Modifier.size(16.dp)) },
        trailingIcon = {
            IconButton(onClick = { showKey = !showKey }) {
                Icon(if (showKey) Icons.Default.VisibilityOff else Icons.Default.Visibility, contentDescription = "Toggle Key", modifier = Modifier.size(16.dp))
            }
        },
        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
        modifier = Modifier.fillMaxWidth()
    )

    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        models.forEach { m ->
            FilterChip(
                selected = modelId == m,
                onClick = { vm.setAiModel(m) },
                label = { Text(m, fontSize = 10.sp) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MexxzAiViolet.copy(alpha = 0.2f), selectedLabelColor = MexxzAiViolet)
            )
        }
    }

    OutlinedTextField(
        value = prompt,
        onValueChange = { vm.setAiPrompt(it) },
        label = { Text("Mastering Direction", fontSize = 11.sp) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )

    Button(
        onClick = { vm.verifyAndMasterWithGemini() },
        enabled = !busy,
        colors = ButtonDefaults.buttonColors(containerColor = MexxzAiViolet, contentColor = Color(0xFF140724)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(if (busy) "Scanning..." else "Verify Key & AI Master Frame", fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }

    if (status.isNotBlank()) {
        Text(status, color = MexxzCyan, fontSize = 10.sp)
    }
}

@Composable
private fun AudioTab(vm: StudioViewModel, edit: com.mexxz.enhancer.core.model.StudioEditState) {
    val a = edit.audio
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("Mute Original Audio", color = MexxzFg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Switch(
            checked = a.muted,
            onCheckedChange = { m -> vm.updateEdit { it.copy(audio = it.audio.copy(muted = m)) } },
            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF041215), checkedTrackColor = MexxzCyan)
        )
    }
    StudioSlider("Volume Gain", a.volumeGain, 0f..2.2f, MexxzCyan, { "${(it * 100).roundToInt()}%" }) { x ->
        vm.updateEdit(false) { it.copy(audio = a.copy(volumeGain = x)) }
    }
    StudioSlider("Voice Clarity EQ", a.voiceClarity, 0f..1f, MexxzEmerald) { x ->
        vm.updateEdit(false) { it.copy(audio = a.copy(voiceClarity = x)) }
    }
    StudioSlider("Fade In (sec)", a.fadeInSec, 0f..5f, MexxzAiViolet) { x ->
        vm.updateEdit(false) { it.copy(audio = a.copy(fadeInSec = x)) }
    }
    StudioSlider("Fade Out (sec)", a.fadeOutSec, 0f..5f, MexxzAiViolet) { x ->
        vm.updateEdit(false) { it.copy(audio = a.copy(fadeOutSec = x)) }
    }
}

private fun formatTimeMs(ms: Long): String {
    val s = (ms / 1000L).coerceAtLeast(0L)
    return "%02d:%02d".format(s / 60L, s % 60L)
}
